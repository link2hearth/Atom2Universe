package com.Atom2Universe.app.crypto.rpg.ui

import android.view.Gravity
import android.view.ViewGroup
import android.view.Window
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import com.Atom2Universe.app.R
import com.Atom2Universe.app.crypto.rpg.engine.RpgEngine
import com.Atom2Universe.app.crypto.rpg.engine.RpgPals
import com.Atom2Universe.app.games.pixel.PxSprite
import com.Atom2Universe.app.util.ImmersiveDialog
import com.google.android.flexbox.FlexboxLayout

/**
 * La taverne (lots 3 et 4 des découvertes, 27/11/2026 ; reprise de celle d'avant la refonte, sans recrutement ni
 * vivres) : les compagnons trouvés, en cases carrées, et l'ombre de ceux qui restent. En haut, comme au bestiaire, la
 * révélation de ce qui vient d'arriver (un compagnon, une apparence) ; un toucher sur un compagnon ouvre le choix de
 * ses apparences trouvées. Tous ceux qu'on a se battent derrière le héros.
 */
internal class RpgTeamPage(private val ui: RpgUi, private val engine: RpgEngine, private val onChanged: () -> Unit) : RpgPage {
    private val activity = ui.activity
    private val palette = ui.palette
    private val art = ui.art
    private val names = ui.res.getStringArray(R.array.rpg_pals)
    private val skinNames = ui.res.getStringArray(R.array.rpg_pal_skins)
    private val list = ui.column()
    override val view = ScrollView(activity).apply { addView(list); isVerticalScrollBarEnabled = false }

    private fun px(v: Float) = ui.px(v)
    private val wrap = ViewGroup.LayoutParams.WRAP_CONTENT
    private val fill = ViewGroup.LayoutParams.MATCH_PARENT
    private val side get() = px(if (ui.wide) 92f else 76f)

    /** Le rang de chaque apparence dans [skinNames] : toutes, dans l'ordre du catalogue. */
    private val skinOrder = RpgPals.ALL.flatMap { it.skins.toList() }
    private fun skinName(skin: String): String = skinNames.getOrElse(skinOrder.indexOf(skin)) { skin }

    private var shape = ""
    private fun shapeOf(): String {
        val s = engine.state
        return s.pals.joinToString(",") + "|" + s.palSkins.size + "|" + s.palNew.size + "|" + s.egg + s.eggKills / 3 + "|" + s.traveller
    }

    override fun tick() { if (shapeOf() != shape) refresh() }

    override fun refresh() {
        list.removeAllViews()
        shape = shapeOf()
        val s = engine.state
        reveal()
        // Ce qui attend sur le chemin : l'œuf qui couve, le voyageur à délivrer.
        if (s.egg.isNotEmpty()) note(activity.getString(R.string.rpg_pal_egg, s.eggKills, RpgPals.EGG_KILLS))
        if (s.traveller.isNotEmpty()) note(activity.getString(R.string.rpg_pal_traveller))
        list.addView(ui.label(13f, palette.secondary, bold = true).apply {
            text = activity.getString(R.string.rpg_join2, activity.getString(R.string.rpg_companions),
                activity.getString(R.string.rpg_bag_count, s.pals.size, RpgPals.ALL.size))
            setPadding(0, px(2f), 0, 0)
        })
        val grid = ui.flow()
        for (pal in RpgPals.ALL) {
            val owned = pal.key in s.pals
            val skin = if (owned) s.palWear[pal.key] ?: pal.skins.first { it in s.palSkins } else pal.skins[0]
            val cell = FrameLayout(activity).apply {
                background = ui.surface(palette.raised, 12f, palette.outline, 1f)
                contentDescription = if (owned) names[RpgPals.index(pal.key)] else "?"
                if (owned) setOnClickListener { pickSkin(pal.key) }
            }
            grid.addView(cell, FlexboxLayout.LayoutParams(side, side).apply { val m = px(3f); setMargins(m, m, m, m) })
            val idle = art.palLook(skin).idle.frames[0]
            cell.addView(RpgPixelView(activity, if (owned) idle else shadow(idle)), FrameLayout.LayoutParams(fill, fill).apply {
                setMargins(px(10f), px(if (owned) 6f else 10f), px(10f), px(if (owned) 18f else 10f))
            })
            if (!owned) continue
            val found = pal.skins.count { it in s.palSkins }
            cell.addView(small(names[RpgPals.index(pal.key)]), FrameLayout.LayoutParams(fill, wrap, Gravity.BOTTOM).apply {
                bottomMargin = px(3f); leftMargin = px(3f); rightMargin = px(3f)
            })
            // Combien d'apparences trouvées, quand il en a plusieurs.
            if (pal.skins.size > 1) cell.addView(small(activity.getString(R.string.rpg_bag_count, found, pal.skins.size)),
                FrameLayout.LayoutParams(wrap, wrap, Gravity.TOP or Gravity.END).apply { topMargin = px(2f); rightMargin = px(4f) })
        }
        list.addView(grid, LinearLayout.LayoutParams(fill, wrap).apply { topMargin = px(3f) })
    }

    private fun note(text: String) {
        list.addView(ui.label(13f, palette.text).apply { this.text = text; setPadding(0, 0, 0, px(6f)) })
    }

    private fun small(text: String) = ui.label(10f, palette.secondary).apply {
        this.text = text; maxLines = 1; gravity = Gravity.CENTER; ellipsize = android.text.TextUtils.TruncateAt.END
    }

    /** L'ombre d'un dessin : ce qu'on n'a pas encore trouvé. */
    private fun shadow(sp: PxSprite): PxSprite {
        val src = sp.px
        return PxSprite(sp.w, sp.h, IntArray(src.size) { if (src[it] ushr 24 != 0) SHADOW else 0 })
    }

    // ── La révélation ─────────────────────────────────────────────────────────────────────────

    private val findScene by lazy { RpgChestScene(art, lair = false) }
    private var findView: RpgChestView? = null
    private val findTitle = ui.label(15f, palette.text, bold = true).apply { gravity = Gravity.CENTER }
    private val findName = ui.label(13f, palette.secondary, bold = true).apply { gravity = Gravity.CENTER }
    private var showing = ""

    /** En haut de la page tant qu'une arrivée attend ([RpgEngine.seenPal]) : toucher la scène passe l'animation, puis montre la suivante. */
    private fun reveal() {
        val skin = engine.state.palNew.firstOrNull() ?: return
        val pal = RpgPals.ofSkin(skin) ?: return
        val view = findView ?: RpgChestView(activity, findScene) { findName.text = label(showing) }.also { v ->
            findView = v
            v.setOnClickListener {
                if (findScene.busy) findScene.skip()
                else if (showing.isNotEmpty()) { engine.seenPal(showing); showing = ""; refresh(); onChanged() }
            }
        }
        if (showing != skin) {
            showing = skin
            val look = art.palLook(skin)
            findScene.showBeast(look.idle.frames, 8f, false)
            view.arm()
            // Sa toute première apparence (la première de ses apparences trouvées) : c'est lui qui arrive ; sinon, une de plus.
            val first = engine.state.palSkins.first { RpgPals.ofSkin(it) === pal } == skin
            findTitle.text = activity.getString(if (first) R.string.rpg_pal_join else R.string.rpg_pal_skin)
            findName.text = ""
        }
        list.addView(findTitle, LinearLayout.LayoutParams(fill, wrap).apply { bottomMargin = px(4f) })
        list.addView(view, LinearLayout.LayoutParams(fill, wrap))
        list.addView(findName, LinearLayout.LayoutParams(fill, wrap).apply { topMargin = px(4f); bottomMargin = px(10f) })
    }

    private fun label(skin: String): String {
        val pal = RpgPals.ofSkin(skin) ?: return ""
        val name = names[RpgPals.index(pal.key)]
        return if (pal.skins.size > 1) activity.getString(R.string.rpg_join2, name, skinName(skin)) else name
    }

    // ── Le choix des apparences ───────────────────────────────────────────────────────────────

    /** Les apparences du compagnon [key] : celles trouvées se choisissent d'un toucher, les autres restent dans l'ombre. */
    private fun pickSkin(key: String) {
        val pal = RpgPals.of(key) ?: return
        val s = engine.state
        val metrics = ui.res.displayMetrics
        val width = minOf((metrics.widthPixels * .96f).toInt(), px(520f))
        val root = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            background = ui.surface(palette.surface, 20f, palette.accent, 2f)
            setPadding(px(14f), px(12f), px(14f), px(12f))
        }
        root.addView(ui.label(15f, palette.text, bold = true).apply { text = names[RpgPals.index(key)] })
        val grid = ui.flow()
        val dialog = ImmersiveDialog(activity)
        for (skin in pal.skins) {
            val found = skin in s.palSkins
            val on = s.palWear[key] == skin
            val cell = FrameLayout(activity).apply {
                background = ui.surface(if (on) palette.cellHighlight else palette.raised, 12f, if (on) palette.accent else palette.outline, if (on) 3f else 1f)
                contentDescription = if (found) skinName(skin) else "?"
                if (found) setOnClickListener {
                    if (engine.wearPal(key, skin)) { onChanged(); refresh() }
                    dialog.dismiss()
                }
            }
            val idle = art.palLook(skin).idle.frames[0]
            cell.addView(RpgPixelView(activity, if (found) idle else shadow(idle)), FrameLayout.LayoutParams(fill, fill).apply {
                setMargins(px(8f), px(6f), px(8f), px(if (found) 18f else 8f))
            })
            if (found) cell.addView(small(skinName(skin)), FrameLayout.LayoutParams(fill, wrap, Gravity.BOTTOM).apply {
                bottomMargin = px(3f); leftMargin = px(3f); rightMargin = px(3f)
            })
            grid.addView(cell, FlexboxLayout.LayoutParams(side, side).apply { val m = px(3f); setMargins(m, m, m, m) })
        }
        root.addView(ScrollView(activity).apply { isVerticalScrollBarEnabled = false; addView(grid) },
            LinearLayout.LayoutParams(fill, wrap).apply { topMargin = px(8f) })
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)
        dialog.setContentView(root)
        dialog.setCanceledOnTouchOutside(true)
        dialog.window?.setLayout(width, ViewGroup.LayoutParams.WRAP_CONTENT)
        dialog.window?.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
        dialog.show()
    }

    private companion object {
        const val SHADOW = 0xFF2A2A33.toInt()
    }
}
