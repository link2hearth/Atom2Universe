package com.Atom2Universe.app.games.roguelike

import android.content.Context
import android.graphics.Canvas
import android.os.SystemClock
import android.util.AttributeSet
import android.view.MotionEvent
import com.Atom2Universe.app.R
import com.Atom2Universe.app.games.pixel.PxPal
import com.Atom2Universe.app.games.pixel.PxScreen
import com.Atom2Universe.app.games.survivor.SvPose
import java.util.IdentityHashMap
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Les lignes du journal dont certains arguments sont des montants (PV, or) : ceux-là sont abrégés
 * au-delà de 100 000 et leur chaîne attend `%s`. Les autres nombres (étage…) restent tels quels.
 */
private val LOG_AMOUNT_ARGS: Map<Int, Set<Int>> = mapOf(
    R.string.roguelike_log_rest to setOf(0, 1),
    R.string.roguelike_log_camp_rest to setOf(0, 1),
    R.string.roguelike_log_victory to setOf(0),
    R.string.roguelike_log_gold_pickup to setOf(0),
    R.string.roguelike_log_sold to setOf(1),
    R.string.roguelike_log_forged to setOf(1),
)

/** Résout une entrée de journal : les arguments Labeled/Equipment sont d'abord traduits en texte. */
private fun LogEntry.resolve(context: Context): String {
    val amounts = LOG_AMOUNT_ARGS[keyRes].orEmpty()
    val resolvedArgs = args.mapIndexed { i, a ->
        when {
            a is Equipment -> LootSystem.displayName(context, a)
            a is Labeled   -> context.getString(a.labelRes)
            i in amounts && a is Int -> DungeonNumbers.format(context, a)
            else           -> a
        }
    }
    return context.getString(keyRes, *resolvedArgs.toTypedArray())
}

/**
 * La carte : exploration au glisser, monstres visibles, feu de camp, escalier, butin. Tout est
 * dessiné en pixel art dans l'écran virtuel de [DgView] : cases de 32 px, bandeau en haut,
 * journal en bas. Le combat, lui, a son propre écran ([CombatView]).
 */
internal class RoguelikeView @JvmOverloads constructor(ctx: Context, attrs: AttributeSet? = null) : DgView(ctx, attrs) {

    var game: RoguelikeGame? = null
    var onMove:           ((Int, Int) -> Unit)? = null
    var onDescend:        (() -> Unit)? = null
    var onCloseStairs:    (() -> Unit)? = null
    var onEquipItem:      (() -> Unit)? = null
    var onStashDrop:      (() -> Unit)? = null
    var onRestartAfterDeath: (() -> Unit)? = null
    /** Le menu du feu de camp : partir pour un étage déjà atteint, ou refaire l'étage. */
    var onTravel:         ((Int) -> Unit)? = null
    var onRegenerate:     (() -> Unit)? = null
    var onBack:           (() -> Unit)? = null
    /** Appui de trois secondes sur Retour : le mode d'essai. */
    var onSecret:         (() -> Unit)? = null
    /** Le choix de la musique : 0 classique, 1 originale, 2 sans musique. */
    var onPickMusic:      ((Int) -> Unit)? = null
    var musicChoice = 0
    private var musicMenu = false
    var onOpenInventory:  (() -> Unit)? = null
    var musicOn = true
    /**
     * Vrai quand un panneau opaque (inventaire, lexique…) recouvre la carte : elle garde sa
     * dernière image et ne se redessine plus, jusqu'à ce que la fonction redevienne fausse.
     */
    var isCovered: () -> Boolean = { false }

    private val clockOrigin = SystemClock.uptimeMillis()
    private fun now() = SystemClock.uptimeMillis()
    private val pose = SvPose()
    private var heroLook: DgArt.HeroLook? = null

    // Le héros glisse d'une case à l'autre.
    private var drawnLevel: DungeonLevel? = null
    private var lastPos: Pos? = null
    private var fromX = 0f; private var fromY = 0f
    private var moveAt = 0L
    private var heroStride = 0f
    private var facingLeft = false

    /** Où un groupe est dessiné : il glisse lui aussi, et ses pattes comptent ses pas. */
    private class PackView(var x: Int, var y: Int) { var fromX = x.toFloat(); var fromY = y.toFloat(); var at = 0L; var stride = 0f; var left = false }
    private val packViews = IdentityHashMap<MonsterPack, PackView>()

    private var mapOpen = false
    private var campOpen = false
    private var campFloor = 1

    // Ce qui ne bouge pas de l'étage, par case.
    private var cellLevel: DungeonLevel? = null
    private var cellPassage = arrayOfNulls<MapPassage>(0)
    private var cellWaterway = arrayOfNulls<MapWaterway>(0)
    private var cellScenery = arrayOfNulls<MapScenery>(0)
    private var cellMonument = IntArray(0)
    /** 0 sol, 1 face de mur, 2 dessus de mur, 3 obstacle de plein air. */
    private var cellKind = ByteArray(0)

    // Les trois dernières lignes du journal, traduites une seule fois
    private val hudEntries = arrayOfNulls<LogEntry>(3)
    private val hudLines = arrayOfNulls<String>(3)

    private var coverPollPending = false
    private val coverPoll = Runnable {
        coverPollPending = false
        if (!isAttachedToWindow) return@Runnable
        if (isCovered()) watchCover() else invalidate()
    }

    /** Sous un panneau, un simple coup d'œil tous les quarts de seconde. */
    private fun watchCover() {
        if (coverPollPending) return
        coverPollPending = true
        postDelayed(coverPoll, 250L)
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        stopHold()
        removeCallbacks(coverPoll); removeCallbacks(secretPress)
        coverPollPending = false
        packViews.clear()
        cellLevel = null
    }

    // ── Dessin ──────────────────────────────────────────────────────────────────

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val g = game ?: return
        val s = screen
        val time = now()
        if (drawnLevel !== g.level) {
            drawnLevel = g.level
            packViews.clear()
            lastPos = null
            mapOpen = false; campOpen = false
        }
        prepareCells(g.level)
        trackHero(g, time)
        buttons.clear()
        s.clear(PxPal.BLACK)
        if (mapOpen) drawMiniMap(s, g, time) else drawWorld(s, g, time)
        drawBanner(s, g)
        if (!mapOpen) drawLog(s, g)
        val overlay = g.stairsOpen || g.forgeOpen || g.pendingEquipDrop != null || g.deathReport != null || campOpen
        when {
            g.deathReport != null -> drawDeath(s, g)
            g.pendingEquipDrop != null -> drawLoot(s, g)
            g.stairsOpen -> drawStairs(s, g)
            campOpen -> drawCamp(s, g)
        }
        if (!overlay && !mapOpen) drawSwipe(s)
        if (musicMenu) drawMusicMenu(s)
        present(canvas)
        // Sous l'écran de combat, la carte garde sa dernière image.
        if (isShown && g.combat == null) {
            when {
                isCovered() -> watchCover()
                time - moveAt < STEP_MS + 40 || packViews.values.any { time - it.at < STEP_MS + 40 } -> postInvalidateOnAnimation()
                else -> postInvalidateDelayed(70L)
            }
        }
    }

    private fun trackHero(g: RoguelikeGame, time: Long) {
        val p = g.playerPos; val last = lastPos
        if (last != null && last != p) {
            if (last.chebyshev(p) == 1) {
                val (hx, hy) = heroAt(time)
                fromX = hx; fromY = hy; moveAt = time
                heroStride += DgGround.TILE
            } else { fromX = p.x.toFloat(); fromY = p.y.toFloat(); moveAt = 0L }
            if (p.x != last.x) facingLeft = p.x < last.x
        } else if (last == null) { fromX = p.x.toFloat(); fromY = p.y.toFloat(); moveAt = 0L }
        lastPos = p
    }

    /** La place du héros à l'écran, en cases : il glisse pendant [STEP_MS]. */
    private fun heroAt(time: Long): Pair<Float, Float> {
        val p = lastPos ?: return 0f to 0f
        val k = ((time - moveAt) / STEP_MS.toFloat()).coerceIn(0f, 1f)
        return (fromX + (p.x - fromX) * k) to (fromY + (p.y - fromY) * k)
    }

    private var camX = 0; private var camY = 0

    private fun drawWorld(s: PxScreen, g: RoguelikeGame, time: Long) {
        val lv = g.level
        val t = (time - clockOrigin) / 1000f
        val tile = DgGround.TILE
        val (hx, hy) = heroAt(time)
        val top = BANNER; val areaH = vh - BANNER - LOG
        val mapW = lv.w * tile; val mapH = lv.h * tile
        camX = if (mapW <= vw) (mapW - vw) / 2 else ((hx + .5f) * tile - vw / 2f).roundToInt().coerceIn(0, mapW - vw)
        camY = (if (mapH <= areaH) (mapH - areaH) / 2 else ((hy + .5f) * tile - areaH / 2f).roundToInt().coerceIn(0, mapH - areaH)) - top
        val minX = maxOf(0, Math.floorDiv(camX, tile)); val maxX = minOf(lv.w - 1, (camX + vw) / tile)
        val minY = maxOf(0, Math.floorDiv(camY, tile)); val maxY = minOf(lv.h - 1, (camY + vh) / tile + 1)

        // Les sols, les murs et l'eau.
        for (ty in minY..maxY) for (tx in minX..maxX) {
            if (!lv.explored[ty][tx]) continue
            drawGround(s, lv, tx, ty, tx * tile - camX, ty * tile - camY, !lv.visible[ty][tx], t)
        }
        // Puis rangée par rangée, du fond vers l'avant : ce qui est haut recouvre la rangée du dessus.
        val heroRow = (hy + .49f).toInt()
        for (ty in minY..maxY) {
            for (tx in minX..maxX) {
                if (!lv.explored[ty][tx]) continue
                drawObjects(s, g, tx, ty, tx * tile - camX, ty * tile - camY, !lv.visible[ty][tx], t)
            }
            for (pack in lv.packs) if (pack.alive) drawPack(s, g, pack, ty, time, t)
            if (heroRow == ty) drawHero(s, g, hx, hy, time, t)
        }
        // Les marques au-dessus des groupes.
        for (pack in lv.packs) {
            if (!pack.alive || !lv.visible[pack.pos.y][pack.pos.x]) continue
            val v = packViews[pack] ?: continue
            val (px, py) = packAt(v, pack, time)
            val cx = (px * tile - camX + tile / 2f).roundToInt(); val footY = (py * tile - camY + tile - 5f).roundToInt()
            val body = art.body(pack.types.first(), 1)
            if (pack.types.size > 1) art.text(s, context.getString(R.string.roguelike_pack_size, pack.types.size), cx + 15, footY - 5, PxPal.WHITE, 2)
            if (pack.state == PackState.CHASING) {
                val by = footY - art.height(body).roundToInt() - 13 + if ((time / 220) % 2 == 0L) 0 else 1
                s.disc(cx.toFloat(), by + 4f, 6f, PxPal.BLACK); s.disc(cx.toFloat(), by + 4f, 5f, PxPal.RED)
                art.text(s, context.getString(R.string.roguelike_chase_mark), cx + 1, by + 1, PxPal.WHITE, 1, shadow = 0)
            }
        }
        if (g.isExploring && g.isChased) art.text(s, context.getString(R.string.roguelike_hint_chased), vw / 2, vh - LOG - 13, PxPal.FLAME, 1)
    }

    private fun drawGround(s: PxScreen, lv: DungeonLevel, tx: Int, ty: Int, sx: Int, sy: Int, dim: Boolean, t: Float) {
        val tile = DgGround.TILE
        val i = ty * lv.w + tx
        val ground = DgGround.of(lv.themeAt(tx, ty))
        val water = cellWaterway[i]
        when {
            water != null -> DgGround.water(s, sx, sy, tx, ty, t, water.horizontalFlow, dim)
            cellKind[i] == KIND_FACE -> {
                val v = ground.faceIndex(DgGround.hash(tx, ty, 7))
                DgGround.blit(s, if (dim) ground.faceDim[v] else ground.face[v], tile, 0, 0, sx, sy, tile, tile)
            }
            cellKind[i] == KIND_ROOF -> {
                val k = if (dim) DgGround.DIM else 1f
                if (ground.roofs.isEmpty()) s.rect(sx, sy, tile, tile, DgGround.scale(ground.roof, k))
                else { val v = ground.roofIndex(DgGround.hash(tx, ty, 11)); DgGround.blit(s, if (dim) ground.roofsDim[v] else ground.roofs[v], tile, 0, 0, sx, sy, tile, tile) }
                val rim = DgGround.scale(ground.roofRim, k)
                if (kindAt(lv, tx - 1, ty) == KIND_FLOOR) s.rect(sx, sy, 2, tile, rim)
                if (kindAt(lv, tx + 1, ty) == KIND_FLOOR) s.rect(sx + tile - 2, sy, 2, tile, rim)
                if (kindAt(lv, tx, ty - 1) == KIND_FLOOR) s.rect(sx, sy, tile, 2, rim)
            }
            else -> {
                val f = DgGround.FLOOR
                DgGround.blit(s, if (dim) ground.floorDim else ground.floor, f, (tx * tile) % f, (ty * tile) % f, sx, sy, tile, tile)
                // L'ombre du mur du dessus tombe sur le sol.
                if (kindAt(lv, tx, ty - 1) == KIND_FACE) DgGround.darken(s, sx, sy, tile, 5, .68f)
                cellPassage[i]?.let { if (it.kind == PassageKind.PATH) drawPath(s, sx, sy, it.connections, dim) }
            }
        }
    }

    /** Un chemin de terre : une pastille au milieu de la case, reliée aux côtés qui continuent. */
    private fun drawPath(s: PxScreen, sx: Int, sy: Int, bits: Int, dim: Boolean) {
        val k = if (dim) DgGround.DIM else 1f
        val soil = DgGround.scale(PxPal.of('r'), k); val edge = DgGround.scale(PxPal.of('q'), k)
        fun slab(x: Int, y: Int, w: Int, h: Int) { s.rect(sx + x - 1, sy + y - 1, w + 2, h + 2, edge); s.rect(sx + x, sy + y, w, h, soil) }
        slab(10, 10, 12, 12)
        if (bits and 1 != 0) slab(11, 0, 10, 12)
        if (bits and 2 != 0) slab(20, 11, 12, 10)
        if (bits and 4 != 0) slab(11, 20, 10, 12)
        if (bits and 8 != 0) slab(0, 11, 12, 10)
        s.rect(sx + 11, sy + 11, 10, 10, soil)
    }

    private fun drawObjects(s: PxScreen, g: RoguelikeGame, tx: Int, ty: Int, sx: Int, sy: Int, dim: Boolean, t: Float) {
        val lv = g.level
        val tile = DgGround.TILE
        val i = ty * lv.w + tx
        fun put(name: String, bottomY: Int = sy + tile, centerX: Int = sx + tile / 2, glass: String? = null) {
            val sp = art.sprite(name, glass = glass).let { if (dim) art.dim(it) else it }
            s.blit(sp, centerX - sp.w / 2, bottomY - sp.h)
        }
        val frame = if (((t * 5f).toInt() + tx) % 2 == 0) "a" else "b"
        // Un mausolée : dessiné d'un bloc quand on arrive à sa rangée du bas.
        val monument = cellMonument[i]
        if (monument >= 0) {
            val m = lv.mausoleums[monument]
            if (tx == m.x && ty == m.y + CemeteryMonuments.SIZE - 1) put("sc_mausoleum", centerX = sx + tile)
            return
        }
        if (cellKind[i] == KIND_OBSTACLE) {
            val ground = DgGround.of(lv.themeAt(tx, ty))
            val h = DgGround.hash(tx, ty, 3)
            val name = when {
                lv.themeAt(tx, ty) == DungeonTheme.FOREST -> if (DungeonTheme.isJungle(tx, ty)) "ob_forest_3" else "ob_forest_${h % 3}"
                h % 7 == 0 -> "ob_rock_${h / 7 % 2}"
                ground.obstacles.isNotEmpty() -> ground.obstacles[h % ground.obstacles.size]
                else -> "ob_rock_0"
            }
            put(name, bottomY = sy + tile - 1)
        }
        cellWaterway[i]?.let { if (it.bridge) put(if (it.horizontalFlow) "sc_bridge_ns" else "sc_bridge_ew") }
        cellPassage[i]?.let { p ->
            val way = if (p.horizontal) "ew" else "ns"
            when (p.kind) {
                PassageKind.DOOR -> put("sc_door_$way")
                PassageKind.GATE -> put("sc_gate_$way")
                PassageKind.PORTCULLIS -> put("sc_portcullis_$way")
                PassageKind.FENCE -> put("sc_fence_$way")
                PassageKind.PATH -> Unit
            }
        }
        cellScenery[i]?.let { sc ->
            when (sc.kind) {
                // Le feu un peu à gauche de sa case : le héros s'assoit à côté, pas dedans.
                SceneryKind.BONFIRE -> put("sc_bonfire_$frame", bottomY = sy + tile - 5, centerX = sx + 9)
                SceneryKind.CAMPFIRE -> put("sc_campfire_$frame")
                SceneryKind.RAIL -> put(railName(sc.connections))
                SceneryKind.MARSH -> put("sc_marsh_${sc.variant % 2}")
                SceneryKind.CLIFF -> put("sc_cliff_${sc.variant % 2}")
                else -> if (sc.kind.span == 1) put("sc_${sc.kind.name.lowercase()}")
                    // Un grand décor : dessiné d'un bloc quand on arrive à son coin bas gauche.
                    else if (sc.column == 0 && sc.row == sc.kind.span - 1) {
                        // Avec son dessus, il monte d'une case : le dessin en pixels fins, s'il existe.
                        val big = "big_${sc.kind.name.lowercase()}"
                        put(if (art.has(big)) big else "sc_${sc.kind.name.lowercase()}", centerX = sx + tile)
                    }
            }
        }
        if (lv.forge?.let { it.x == tx && it.y == ty } == true) put("sc_forge")
        if (lv.tiles[ty][tx] == TileType.STAIRS_DOWN && monument < 0) put("sc_stairs")
        if (!dim) for (item in lv.items) {
            if (item.pos.x != tx || item.pos.y != ty) continue
            val hop = if (sin(t * 4f + tx) > .6f) 1 else 0
            if (item.type == ItemType.GOLD) put("sc_gold", bottomY = sy + tile - 8 - hop)
            else put("sc_relic", bottomY = sy + tile - 4, glass = item.relic?.let { DgArt.elementRamp(it.element) })
        }
    }

    private fun railName(bits: Int): String = when (bits and 15) {
        1, 4, 5 -> "sc_rail_ns"
        2, 8, 10 -> "sc_rail_ew"
        3 -> "sc_rail_ne"; 9 -> "sc_rail_nw"; 6 -> "sc_rail_se"; 12 -> "sc_rail_sw"
        0 -> "sc_rail_ew"
        else -> "sc_rail_x"
    }

    private fun packAt(v: PackView, pack: MonsterPack, time: Long): Pair<Float, Float> {
        val k = ((time - v.at) / STEP_MS.toFloat()).coerceIn(0f, 1f)
        return (v.fromX + (pack.pos.x - v.fromX) * k) to (v.fromY + (pack.pos.y - v.fromY) * k)
    }

    private fun drawPack(s: PxScreen, g: RoguelikeGame, pack: MonsterPack, row: Int, time: Long, t: Float) {
        val lv = g.level
        val tile = DgGround.TILE
        val v = packViews.getOrPut(pack) { PackView(pack.pos.x, pack.pos.y) }
        if (v.x != pack.pos.x || v.y != pack.pos.y) {
            val (px, py) = packAt(v, pack, time)
            val near = abs(v.x - pack.pos.x) <= 1 && abs(v.y - pack.pos.y) <= 1
            v.fromX = if (near) px else pack.pos.x.toFloat(); v.fromY = if (near) py else pack.pos.y.toFloat()
            if (pack.pos.x != v.x) v.left = pack.pos.x < v.x
            v.x = pack.pos.x; v.y = pack.pos.y; v.at = time; v.stride += tile
        }
        val (px, py) = packAt(v, pack, time)
        if ((py + .49f).toInt() != row || !lv.visible[pack.pos.y][pack.pos.x]) return
        val moving = time - v.at < STEP_MS
        val body = art.body(pack.types.first(), 1)
        val footX = px * tile - camX + tile / 2f; val footY = py * tile - camY + tile - 5f
        pose.t = t; pose.seed = pack.home.x * 31 + pack.home.y * 17
        pose.stride = v.stride - if (moving) tile * (1f - (time - v.at) / STEP_MS.toFloat()) else 0f
        pose.windup = 0f; pose.strike = 0f; pose.hurt = 0f; pose.hp = 1f; pose.mode = 0
        val hero = g.playerPos
        val left = if (pack.state == PackState.CHASING && !moving) hero.x < pack.pos.x else v.left
        pose.aimX = 1f; pose.aimY = 0f
        art.shadow(s, footX, footY, body.halfWidth)
        art.creature(s, body, footX, footY, pose, left)
    }

    private fun drawHero(s: PxScreen, g: RoguelikeGame, hx: Float, hy: Float, time: Long, t: Float) {
        val tile = DgGround.TILE
        val look = heroLook?.takeIf { it.matches(g.hero) } ?: art.HeroLook(g.hero, 1).also { heroLook = it }
        val moving = time - moveAt < STEP_MS
        val footX = hx * tile - camX + tile / 2f + if (g.onCampTile() && !moving) 9f else 0f
        val footY = hy * tile - camY + tile - 5f
        val stride = heroStride - if (moving) tile * (1f - (time - moveAt) / STEP_MS.toFloat()) else 0f
        art.shadow(s, footX, footY, 7f)
        art.hero(s, look, footX, footY, if (moving) DgArt.HeroPose.WALK else DgArt.HeroPose.IDLE, t, stride, facingLeft)
    }

    // ── Bandeau et journal ──────────────────────────────────────────────────────

    private fun drawBanner(s: PxScreen, g: RoguelikeGame) {
        s.rect(0, 0, vw, BANNER, PxPal.NAVY); s.rect(0, BANNER - 1, vw, 1, PxPal.BLACK); s.rect(0, BANNER - 2, vw, 1, PxPal.SLATE)
        iconButton("icon_back", 2, 1) { onBack?.invoke() }
        iconButton(if (musicOn) "icon_music_on" else "icon_music_off", 26, 1) { musicMenu = !musicMenu }
        iconButton("icon_map", 50, 1, face = if (mapOpen) ACTION else PxPal.SLATE) { if (g.isExploring) { mapOpen = !mapOpen; stopHold() } }
        // Le héros : sa vie, et le sac derrière.
        val h = g.hero
        val bw = 92; val bx = vw - bw - 2
        art.button(s, bx, 1, bw, 22, if (g.isExploring) PxPal.SLATE else PxPal.NAVY)
        s.blitC(art.sprite("icon_bag"), bx + 11f, 11f)
        val ratio = h.hp.toFloat() / h.maxHp.coerceAtLeast(1)
        art.bar(s, bx + 22, 5, bw - 26, 13, ratio, if (ratio > .5f) PxPal.GREEN else if (ratio > .25f) PxPal.ORANGE else PxPal.RED)
        art.text(s, DungeonNumbers.format(context, h.hp) + "/" + DungeonNumbers.format(context, h.maxHp), bx + 22 + (bw - 26) / 2, 8, PxPal.WHITE, 1)
        buttons.add(Btn(bx, 1, bw, 22) { onOpenInventory?.invoke() })
        val title = context.getString(R.string.roguelike_region_floor, g.floor,
            context.getString(g.level.themeAt(g.playerPos.x, g.playerPos.y).label))
        val room = bx - 78
        if (art.width(title) <= room) art.text(s, title, 76 + room / 2, 8, PxPal.CREAM, 1)
        else art.paragraph(s, title, 76, 2, room, PxPal.CREAM, 1)
    }

    /** La liste de la musique, sous son bouton : classique, originale, sans musique. */
    private fun drawMusicMenu(s: PxScreen) {
        val labels = listOf(R.string.roguelike_music_classic, R.string.roguelike_music_original, R.string.roguelike_music_off).map { context.getString(it) }
        val w = labels.maxOf { art.width(it) } + 22
        val x0 = 26; val y0 = BANNER + 2
        buttons.add(Btn(0, 0, vw, vh) { musicMenu = false })
        s.rect(x0 - 2, y0 - 2, w + 4, labels.size * 20 + 10, PxPal.BLACK)
        art.panel(s, x0, y0, w, labels.size * 20 + 6)
        for ((i, label) in labels.withIndex()) {
            val yy = y0 + 4 + i * 20
            if (i == musicChoice) s.rect(x0 + 3, yy, w - 6, 18, PxPal.SLATE)
            art.text(s, label, x0 + 10, yy + 5, if (i == musicChoice) PxPal.YELLOW else PxPal.WHITE)
            buttons.add(Btn(x0, yy, w, 20) { musicMenu = false; onPickMusic?.invoke(i) })
        }
    }

    private fun drawLog(s: PxScreen, g: RoguelikeGame) {
        val count = minOf(3, g.log.size)
        DgGround.darken(s, 0, vh - LOG, vw, LOG, .35f)
        s.rect(0, vh - LOG, vw, 1, PxPal.BLACK)
        for (i in 0 until count) {
            val entry = g.log[g.log.size - count + i]
            if (hudEntries[i] !== entry) { hudEntries[i] = entry; hudLines[i] = entry.resolve(context) }
            val line = hudLines[i] ?: continue
            art.text(s, line, 5, vh - LOG + 4 + i * 11, if (i == count - 1) PxPal.WHITE else PxPal.GREY)
        }
    }

    // ── Mini-carte ──────────────────────────────────────────────────────────────

    private fun drawMiniMap(s: PxScreen, g: RoguelikeGame, time: Long) {
        val lv = g.level
        val areaH = vh - BANNER - 8
        val cell = minOf((vw - 8) / lv.w, areaH / lv.h).coerceIn(2, 12)
        val ox = (vw - lv.w * cell) / 2; val oy = BANNER + 4 + (areaH - lv.h * cell) / 2
        for (y in 0 until lv.h) for (x in 0 until lv.w) {
            if (!lv.explored[y][x]) continue
            val ground = DgGround.of(lv.themeAt(x, y))
            val kind = cellKind[y * lv.w + x]
            val color = when {
                lv.tiles[y][x] == TileType.STAIRS_DOWN -> PxPal.YELLOW
                cellWaterway[y * lv.w + x] != null -> PxPal.BLUE
                kind == KIND_FLOOR && lv.walkable(x, y) -> DgGround.scale(ground.floor[0], .8f)
                kind == KIND_OBSTACLE -> DgGround.scale(ground.floor[0], .4f)
                else -> PxPal.SLATE
            }
            s.rect(ox + x * cell, oy + y * cell, cell, cell, color)
        }
        fun dot(p: Pos, color: Int) = s.rect(ox + p.x * cell - 1, oy + p.y * cell - 1, cell + 2, cell + 2, color)
        dot(lv.start, PxPal.ORANGE)
        lv.forge?.let { if (lv.explored[it.y][it.x]) dot(it, PxPal.PALE) }
        for (item in lv.items) if (lv.visible[item.pos.y][item.pos.x]) dot(item.pos, if (item.type == ItemType.GOLD) PxPal.YELLOW else PxPal.AQUA)
        for (pack in lv.packs) if (pack.alive && lv.visible[pack.pos.y][pack.pos.x]) dot(pack.pos, PxPal.RED)
        if ((time / 300) % 2 == 0L) dot(g.playerPos, PxPal.WHITE) else dot(g.playerPos, PxPal.SKY)
        buttons.add(0, Btn(0, BANNER, vw, vh - BANNER) { mapOpen = false })
    }

    // ── Fenêtres ────────────────────────────────────────────────────────────────

    private fun veil(s: PxScreen) {
        DgGround.darken(s, 0, BANNER, vw, vh - BANNER, .3f)
        // Derrière une fenêtre, seul le bandeau répond encore.
        buttons.removeAll { it.y >= BANNER }
    }

    private fun drawDeath(s: PxScreen, g: RoguelikeGame) {
        val report = g.deathReport ?: return
        veil(s)
        val cy = vh / 2
        art.text(s, context.getString(R.string.roguelike_death_title), vw / 2, cy - 70, PxPal.RED, 1, 3)
        art.paragraph(s, context.getString(R.string.roguelike_death_summary, report.floor, DungeonNumbers.format(context, report.goldLost)),
            20, cy - 30, vw - 40, PxPal.PALE, 1)
        textButton(context.getString(R.string.roguelike_death_restart_floor, report.floor), vw / 2, cy + 10, GO, 1, height = 26) { onRestartAfterDeath?.invoke() }
    }

    private fun drawStairs(s: PxScreen, g: RoguelikeGame) {
        veil(s)
        val pw = minOf(vw - 24, 260); val ph = 96
        val px = (vw - pw) / 2; val py = (vh - ph) / 2
        art.panel(s, px, py, pw, ph)
        art.fit(s, context.getString(R.string.roguelike_stairs_title), vw / 2, py + 10, pw - 16, PxPal.YELLOW)
        art.text(s, context.getString(R.string.roguelike_stairs_next, g.floor + 1), vw / 2, py + 36, PxPal.PALE, 1)
        textButton(context.getString(R.string.roguelike_stairs_descend), px + 10, py + ph - 34, GO, height = 24) { onDescend?.invoke() }
        textButton(context.getString(R.string.roguelike_stairs_stay), px + pw - 10, py + ph - 34, CALM, 2, height = 24) { onCloseStairs?.invoke() }
    }

    private fun drawLoot(s: PxScreen, g: RoguelikeGame) {
        val equip = g.pendingEquipDrop ?: return
        val current = g.hero.equipped[equip.slot]
        veil(s)
        val pw = minOf(vw - 12, 400); val ph = minOf(vh - BANNER - 24, 330)
        val px = (vw - pw) / 2; val py = BANNER + (vh - BANNER - ph) / 2
        art.panel(s, px, py, pw, ph, DgArt.rarity(equip))
        art.text(s, context.getString(R.string.roguelike_loot_found_title, context.getString(equip.slot.labelRes)), vw / 2, py + 8, PxPal.PALE, 1)
        val colW = (pw - 16) / 2
        s.rect(vw / 2, py + 24, 1, ph - 66, PxPal.SLATE)
        val archetype = g.hero.archetype
        val delta = LootSystem.rating(equip, archetype) - (current?.let { LootSystem.rating(it, archetype) } ?: 0)
        drawItemColumn(s, g, equip, px + 6, py + 26, colW, true, delta)
        if (current != null) drawItemColumn(s, g, current, px + 10 + colW, py + 26, colW, false, null)
        else art.paragraph(s, context.getString(R.string.roguelike_loot_nothing_equipped), px + 10 + colW, py + ph / 2 - 20, colW, PxPal.STEEL, 1)
        textButton(context.getString(R.string.roguelike_loot_equip_btn), px + 10, py + ph - 34, ACTION, height = 24) { onEquipItem?.invoke() }
        textButton(context.getString(R.string.roguelike_loot_stash_btn), px + pw - 10, py + ph - 34, CALM, 2, height = 24) { onStashDrop?.invoke() }
    }

    /** Une colonne de la fenêtre de butin : icône, nom (couleur de rareté), note, puis les caractéristiques. */
    private fun drawItemColumn(s: PxScreen, g: RoguelikeGame, equip: Equipment, x: Int, top: Int, w: Int, isNew: Boolean, delta: Int?) {
        val cx = x + w / 2
        var y = top
        art.panel(s, cx - 26, y, 52, 52, DgArt.rarity(equip), PxPal.BLACK)
        s.blitC(art.itemSprite(equip, 2), cx.toFloat(), y + 26f)
        y += 58
        art.text(s, context.getString(if (isNew) R.string.roguelike_loot_new_badge else R.string.roguelike_loot_equipped_badge),
            cx, y, if (isNew) PxPal.YELLOW else PxPal.GREY, 1)
        y += 13
        y += art.paragraph(s, LootSystem.displayName(context, equip), x, y, w, DgArt.rarity(equip), 1) + 2
        y += art.paragraph(s, context.getString(R.string.roguelike_item_subtitle,
            context.getString(if (equip.isotopeZ != null) R.string.inv_legendary else equip.rarity.labelRes),
            context.getString(R.string.roguelike_rating, DungeonNumbers.format(context, LootSystem.rating(equip, g.hero.archetype)))), x, y, w, PxPal.GREY, 1) + 2
        if (delta != null) {
            val text = when {
                delta > 0 -> context.getString(R.string.roguelike_delta_up, DungeonNumbers.format(context, delta))
                delta < 0 -> context.getString(R.string.roguelike_delta_down, DungeonNumbers.format(context, -delta))
                else      -> context.getString(R.string.roguelike_delta_equal)
            }
            art.text(s, text, cx, y, if (delta > 0) PxPal.LIME else if (delta < 0) PxPal.FLAME else PxPal.GREY, 1)
            y += 14
        }
        y += 4
        for (line in LootSystem.describe(context, equip, archetype = g.hero.archetype))
            y += art.paragraph(s, line, x, y, w, if (isNew) PxPal.WHITE else PxPal.PALE, 1) + 1
    }

    private fun drawCamp(s: PxScreen, g: RoguelikeGame) {
        veil(s)
        val deepest = g.hero.deepestFloor.coerceAtLeast(g.floor)
        campFloor = campFloor.coerceIn(1, deepest)
        val pw = minOf(vw - 24, 300); val ph = 150
        val px = (vw - pw) / 2; val py = (vh - ph) / 2
        art.panel(s, px, py, pw, ph, PxPal.ORANGE)
        art.fit(s, context.getString(R.string.roguelike_camp_menu_title), vw / 2, py + 10, pw - 50, PxPal.YELLOW)
        iconButton("icon_close", px + pw - 26, py + 4, face = CALM) { campOpen = false }
        art.text(s, context.getString(R.string.roguelike_camp_menu_floor), vw / 2, py + 38, PxPal.PALE, 1)
        // Le choix de l'étage : un pas ou dix à la fois.
        val row = py + 54
        fun step(label: String, x: Int, by: Int) = textButton(label, x, row, CALM, 1, minWidth = 30, height = 24) { campFloor = (campFloor + by).coerceIn(1, deepest) }
        step("◀◀", vw / 2 - 96, -10); step("◀", vw / 2 - 58, -1); step("▶", vw / 2 + 58, 1); step("▶▶", vw / 2 + 96, 10)
        art.text(s, campFloor.toString(), vw / 2, row + 4, PxPal.WHITE, 1, 2)
        textButton(context.getString(R.string.roguelike_camp_menu_travel), px + 10, py + ph - 34, GO, enabled = campFloor != g.floor, height = 24) {
            campOpen = false; onTravel?.invoke(campFloor)
        }
        textButton(context.getString(R.string.roguelike_camp_menu_regenerate, g.floor), px + pw - 10, py + ph - 34, CALM, 2, height = 24) {
            campOpen = false; onRegenerate?.invoke()
        }
    }

    // ── Glisser visuel ───────────────────────────────────────────────────────────

    private fun drawSwipe(s: PxScreen) {
        if (!touching) return
        val x0 = vx(touchDownX); val y0 = vy(touchDownY)
        val dx = touchCurrX - touchDownX; val dy = touchCurrY - touchDownY
        s.ring(x0, y0, 7f, PxPal.WHITE, dotted = true)
        if (sqrt(dx * dx + dy * dy) < swipeMinPx * .5f) return
        // La flèche montre la direction réellement jouée (8 secteurs), pas le doigt exact
        val (mx, my) = sectorDir(dx, dy)
        val len = if (mx != 0 && my != 0) 13 else 18
        val x1 = (x0 + mx * len).roundToInt(); val y1 = (y0 + my * len).roundToInt()
        s.line(x0.roundToInt(), y0.roundToInt(), x1, y1, PxPal.WHITE)
        s.disc(x1.toFloat(), y1.toFloat(), 3f, PxPal.BLACK); s.disc(x1.toFloat(), y1.toFloat(), 2f, PxPal.YELLOW)
    }

    // ── Cases ───────────────────────────────────────────────────────────────────

    private fun kindAt(lv: DungeonLevel, x: Int, y: Int): Byte = if (lv.inBounds(x, y)) cellKind[y * lv.w + x] else KIND_ROOF

    /** Range par case ce qui ne bouge pas de l'étage (décor, mausolées, nature des murs). */
    private fun prepareCells(lv: DungeonLevel) {
        if (cellLevel === lv) return
        cellLevel = lv
        val n = lv.w * lv.h
        cellPassage = arrayOfNulls(n)
        for ((p, v) in lv.passages) if (lv.inBounds(p.x, p.y)) cellPassage[p.y * lv.w + p.x] = v
        cellWaterway = arrayOfNulls(n)
        for ((p, v) in lv.waterways) if (lv.inBounds(p.x, p.y)) cellWaterway[p.y * lv.w + p.x] = v
        cellScenery = arrayOfNulls(n)
        for ((p, v) in lv.scenery) if (lv.inBounds(p.x, p.y)) cellScenery[p.y * lv.w + p.x] = v
        // Le premier mausolée de la liste l'emporte
        cellMonument = IntArray(n) { -1 }
        lv.mausoleums.forEachIndexed { index, m ->
            for (y in m.y until m.y + CemeteryMonuments.SIZE) for (x in m.x until m.x + CemeteryMonuments.SIZE)
                if (lv.inBounds(x, y) && cellMonument[y * lv.w + x] < 0) cellMonument[y * lv.w + x] = index
        }
        fun wallLike(x: Int, y: Int): Boolean {
            if (!lv.inBounds(x, y)) return true
            val i = y * lv.w + x
            return !lv.walkable(x, y) && cellScenery[i] == null && cellWaterway[i] == null && cellMonument[i] < 0 &&
                cellPassage[i]?.kind != PassageKind.FENCE
        }
        cellKind = ByteArray(n) { i ->
            val x = i % lv.w; val y = i / lv.w
            when {
                !wallLike(x, y) -> KIND_FLOOR
                !DgGround.of(lv.themeAt(x, y)).indoor -> KIND_OBSTACLE
                y + 1 < lv.h && !wallLike(x, y + 1) -> KIND_FACE
                y + 1 < lv.h && !DgGround.of(lv.themeAt(x, y + 1)).indoor -> KIND_FACE
                else -> KIND_ROOF
            }
        }
    }

    // ── Toucher ──────────────────────────────────────────────────────────────────

    private val swipeMinPx get() = 16f * context.resources.displayMetrics.density
    private var touchDownX = 0f; private var touchDownY = 0f
    private var touchCurrX = 0f; private var touchCurrY = 0f
    private var touching   = false
    /** Le bouton sous le doigt à l'appui : il ne part que si on relâche dessus. */
    private var pressed: Btn? = null
    private val secretPress = Runnable { pressed = null; onSecret?.invoke() }

    /** Le héros sous le doigt : sa case, élargie à 48 dp. */
    private fun heroTouched(g: RoguelikeGame, x: Float, y: Float): Boolean {
        val tile = DgGround.TILE
        val cx = g.playerPos.x * tile - camX + tile / 2f; val cy = g.playerPos.y * tile - camY + tile / 2f
        val half = maxOf(tile.toFloat(), 48f * dp) / 2f
        return abs(vx(x) - cx) <= half && abs(vy(y) - cy) <= half
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        val g = game ?: return false
        if (event.pointerCount > 1) { stopHold(); touching = false; pressed = null; removeCallbacks(secretPress); return true }
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                touchDownX = event.x; touchDownY = event.y
                touchCurrX = event.x; touchCurrY = event.y
                pressed = buttonAt(vx(event.x), vy(event.y))
                // Retour tenu trois secondes : l'accès caché au mode d'essai
                if (pressed != null && pressed!!.x < 24 && pressed!!.y < BANNER) postDelayed(secretPress, 3000L)
                touching = pressed == null
                invalidate()
            }
            MotionEvent.ACTION_MOVE -> {
                touchCurrX = event.x; touchCurrY = event.y
                if (pressed != null || !touching) return true
                val dx = touchCurrX - touchDownX; val dy = touchCurrY - touchDownY
                if (sqrt(dx * dx + dy * dy) >= swipeMinPx && canWalk(g)) {
                    val dir = sectorDir(dx, dy)
                    if (dir != holdDir) {
                        // Nouvelle direction : un pas tout de suite, puis la répétition
                        holdDir = dir
                        holdSuspended = false
                        removeCallbacks(holdRepeat)
                        stepHeld()
                        postDelayed(holdRepeat, FIRST_REPEAT_MS)
                    }
                }
                invalidate()
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                removeCallbacks(secretPress)
                val button = pressed
                pressed = null
                if (button != null) {
                    if (event.actionMasked == MotionEvent.ACTION_UP && button.has(vx(event.x), vy(event.y))) button.action()
                    invalidate()
                    return true
                }
                val dx = event.x - touchDownX; val dy = event.y - touchDownY
                val dist = sqrt(dx * dx + dy * dy)
                val tap = dist < swipeMinPx && !movedThisTouch
                val walked = movedThisTouch
                stopHold()
                movedThisTouch = false
                when {
                    !touching || !canWalk(g) -> {}
                    // Un appui sur le héros quand il est au feu : le menu du camp
                    tap && event.actionMasked == MotionEvent.ACTION_UP && g.onCampTile() && heroTouched(g, touchDownX, touchDownY) -> {
                        campFloor = g.floor; campOpen = true
                    }
                    // Glisser trop rapide pour que ACTION_MOVE ait déclenché un pas
                    !walked && dist >= swipeMinPx ->
                        slide(g, sectorDir(dx, dy), dx, dy)?.let { (mx, my) -> onMove?.invoke(mx, my) }
                }
                touching = false; invalidate()
            }
        }
        return true
    }

    // ── Déplacement maintenu ─────────────────────────────────────────────────────

    private companion object {
        const val FIRST_REPEAT_MS = 220L
        const val REPEAT_MS       = 140L
        /** Durée du glissement d'une case à l'autre. */
        const val STEP_MS         = 120L
        const val BANNER = 24
        const val LOG = 40
        const val KIND_FLOOR: Byte = 0
        const val KIND_FACE: Byte = 1
        const val KIND_ROOF: Byte = 2
        const val KIND_OBSTACLE: Byte = 3
        /** Les 8 directions, dans l'ordre des secteurs de 45° (0 = droite, y vers le bas). */
        val DIRS8 = listOf(1 to 0, 1 to 1, 0 to 1, -1 to 1, -1 to 0, -1 to -1, 0 to -1, 1 to -1)
    }

    private var holdDir: Pair<Int, Int>? = null
    private var movedThisTouch = false
    /** Mis en pause quand un nouveau monstre nous repère : on ne fonce pas dedans sans le vouloir. */
    private var holdSuspended = false

    private val holdRepeat = object : Runnable {
        override fun run() {
            if (holdDir == null) return
            stepHeld()
            postDelayed(this, REPEAT_MS)
        }
    }

    private fun canWalk(g: RoguelikeGame) = g.isExploring && !mapOpen && !campOpen

    private fun sectorDir(dx: Float, dy: Float): Pair<Int, Int> {
        val sector = ((atan2(dy, dx) / (PI / 4)).roundToInt() + 8) % 8
        return DIRS8[sector]
    }

    /**
     * Pas voulu, ou glissement le long du mur : une diagonale bloquée devient le pas droit
     * possible (celui que le doigt indique le plus), pratique dans les virages de couloir.
     */
    private fun slide(g: RoguelikeGame, dir: Pair<Int, Int>, dx: Float, dy: Float): Pair<Int, Int>? {
        val lv = g.level; val p = g.playerPos
        val (mx, my) = dir
        // Un groupe sur la case visée : on fonce dessus, c'est le combat
        if (lv.packAt(p.x + mx, p.y + my) != null) return dir
        if (lv.canStep(p, mx, my)) return dir
        if (mx == 0 || my == 0) return null
        val axes = if (abs(dx) >= abs(dy)) listOf(mx to 0, 0 to my) else listOf(0 to my, mx to 0)
        return axes.firstOrNull { (ax, ay) -> lv.canStep(p, ax, ay) }
    }

    private fun stepHeld() {
        val g = game ?: return
        val dir = holdDir ?: return
        if (!canWalk(g) || holdSuspended) return
        val step = slide(g, dir, touchCurrX - touchDownX, touchCurrY - touchDownY) ?: return
        val chasingBefore = g.level.packs.count { it.alive && it.state == PackState.CHASING }
        onMove?.invoke(step.first, step.second)
        movedThisTouch = true
        val chasingAfter = g.level.packs.count { it.alive && it.state == PackState.CHASING }
        if (chasingAfter > chasingBefore || !g.isExploring) holdSuspended = true
    }

    private fun stopHold() {
        holdDir = null
        holdSuspended = false
        removeCallbacks(holdRepeat)
    }
}
