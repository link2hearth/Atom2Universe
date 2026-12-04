package com.Atom2Universe.app.crypto.rpg.ui

import com.Atom2Universe.app.crypto.rpg.engine.RpgAura
import com.Atom2Universe.app.crypto.rpg.engine.RpgEngine
import com.Atom2Universe.app.crypto.rpg.engine.RpgEvents
import com.Atom2Universe.app.crypto.rpg.engine.RpgFoe
import com.Atom2Universe.app.crypto.rpg.engine.RpgPalPerk
import com.Atom2Universe.app.crypto.rpg.engine.RpgPalRole
import com.Atom2Universe.app.crypto.rpg.engine.RpgPals
import com.Atom2Universe.app.crypto.rpg.engine.RpgFinds
import com.Atom2Universe.app.crypto.rpg.engine.RpgPower
import com.Atom2Universe.app.crypto.rpg.engine.RpgReport
import com.Atom2Universe.app.crypto.rpg.engine.RpgRules
import com.Atom2Universe.app.crypto.rpg.engine.RpgSets
import com.Atom2Universe.app.crypto.rpg.engine.RpgSpell
import com.Atom2Universe.app.crypto.rpg.engine.RpgSkins
import com.Atom2Universe.app.crypto.rpg.engine.RpgSlot
import com.Atom2Universe.app.crypto.rpg.engine.RpgWorld
import com.Atom2Universe.app.games.pixel.PxAnim
import com.Atom2Universe.app.games.pixel.PxClouds
import com.Atom2Universe.app.games.pixel.PxHills
import com.Atom2Universe.app.games.pixel.PxColor
import com.Atom2Universe.app.games.pixel.PxDither
import com.Atom2Universe.app.games.pixel.PxFont
import com.Atom2Universe.app.games.pixel.PxLight
import com.Atom2Universe.app.games.pixel.PxPal
import com.Atom2Universe.app.games.pixel.PxRamps
import com.Atom2Universe.app.games.pixel.PxScreen
import com.Atom2Universe.app.games.pixel.PxSprite
import com.Atom2Universe.app.games.pixel.PxVfx
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

/** Les nombres courts de l'idle RPG : 950, 1,2k, 34M… puis aa, ab… Les suffixes et la virgule viennent des textes de l'appli. */
class RpgFormat(private val suffixes: Array<String>, private val decimal: Char) {
    fun short(value: Double): String {
        if (value < 1000.0) return value.toLong().coerceAtLeast(0L).toString()
        var v = value; var k = -1
        // Garde-fou : un infini ne fait pas tourner la boucle sans fin.
        while (v >= 1000.0 && k < 1000) { v /= 1000.0; k++ }
        // Après les suffixes nommés, des lettres : aa, ab, ac… (de quoi dépasser tout ce que le jeu peut compter).
        val suffix = if (k < suffixes.size) suffixes[k] else {
            val n = (k - suffixes.size).coerceAtMost(26 * 26 - 1)
            "" + ('a' + n / 26) + ('a' + n % 26)
        }
        if (v >= 100.0) return v.toInt().toString() + suffix
        val tenths = (v * 10.0).toInt()
        return if (tenths % 10 == 0 || v >= 10.0) (tenths / 10).toString() + suffix
        else (tenths / 10).toString() + decimal + (tenths % 10) + suffix
    }

    fun short(value: Int): String = short(value.toDouble())
    fun short(value: Long): String = short(value.toDouble())
}

/**
 * La bande de combat : avance le jeu d'une image et le peint dans un [PxScreen]. Rien d'Android ici,
 * le banc d'essai en tire aussi ses images. Tout se passe sur une seule file.
 */
class RpgScene(private val art: RpgArt, private val font: PxFont, val engine: RpgEngine, private val format: RpgFormat) {
    var screen = PxScreen(240, 84, 84)
        private set
    private var w = 240
    private var h = 84
    /**
     * Deux couches de plus, posées sur [screen], quand le monstre est dessiné plus fin que la bande (les zombies) :
     * [fine], [RpgArt.ZOMBIE_FINE] fois plus de pixels dans chaque sens, ne porte que lui ; [top], à la taille de la
     * bande, porte ce qui passe devant lui (effets, nombres, compteurs). [layered] dit si elles servent à cette image.
     */
    var fine: PxScreen? = null
        private set
    private val fines = arrayOfNulls<PxScreen>(8)
    var top: PxScreen? = null
        private set
    /**
     * Par-dessus tout le combat (héros, monstre, effets), sous l'interface, [OVER_FINE] fois plus fine que la bande :
     * le médaillon d'une belle pièce présentée ([halo]). Seulement tant qu'il y en a une ([overed]).
     */
    var over: PxScreen? = null
        private set
    var overed = false
        private set
    /**
     * Sous la couche du monstre, [RpgArt.SHAIA_GRAIN] fois plus fine que la bande : un héros dessiné plus fin qu'elle
     * (Shaia), à sa taille, jamais réduit. [heroFined] dit si elle sert à cette image ([layered] l'est alors aussi).
     */
    var heroFine: PxScreen? = null
        private set
    var heroFined = false
        private set
    var layered = false
        private set
    /**
     * La couche de l'équipe, [RpgArt.TEAM_FINE] fois plus fine que la bande, entre elle et le héros fin : les compagnons
     * plus petits que leur dessin ([RpgArt.palFine]) s'y posent, chaque pixel en carré de leurs quarts. [crewed] dit si
     * elle sert à cette image ([layered] l'est alors aussi).
     */
    var crew: PxScreen? = null
        private set
    var crewed = false
        private set
    /**
     * Les couches du décor sous [screen], chacune à sa finesse ([RpgDeck]) : celles du décor montré, et pendant qu'un
     * autre arrive par la droite, les siennes ([deckComing]), à partir de [deckCut] (en pixels de la bande). [screen] est
     * alors transparent là où rien ne le couvre. Null : le décor tient tout entier sur la bande.
     */
    var deckShown: RpgDeck? = null
        private set
    var deckComing: RpgDeck? = null
        private set
    var deckCut = 0
        private set
    /**
     * La couche de l'interface (boutons, ressources, étage, crâne du boss), à la finesse de l'écran :
     * l'écran la pose par-dessus tout. Vide quand le résumé d'une absence couvre la bande.
     */
    val hud = RpgHud()
    private var ground = 72
    private var heroX = 60
    /**
     * Le héros, seul depuis le 27/11/2026 : lui ou elle selon le bouton ♂/♀ ([RpgState.sex], [lookSex]), qui ne change
     * que son apparence. Il se tient en [heroX].
     */
    private var lookSex = engine.state.sex
    private var look = art.hero(engine.state, lookSex)
    /** Combien de coups il a donnés, et le chrono de son coup à l'image d'avant. */
    private var strikes = 0
    private var lastStrike = 0f
    /** Le dessin tiré pour un coup ([slashFor]) : le même pour l'impact et pour le geste. */
    private var chosenN = Int.MIN_VALUE
    private var chosen: PxAnim? = null
    /** Le coup que Shaia est en train de jouer, et quand il a commencé ([startAct]). */
    private var actAnim: PxAnim? = null
    private var actStart = 0f
    /** Le dernier toucher du joueur (temps de la bande) : juste après, les gros coups arrivent plus souvent. */
    private var lastTap = -99f
    /** Les coups du monstre vus jusqu'ici, et son chrono à l'image d'avant : pour alterner parade et coup encaissé. */
    private var foeHits = 0
    private var lastFoeStrike = 9f
    private var time = 0f
    /** Les étincelles autour de son épée ([RpgBladeSparks]), l'heure où elles ont avancé, et ce qu'il fait (il frappe, il court). */
    private val sparks = RpgBladeSparks()
    private var sparkTime = 0f
    private var heroBusy = false
    private var heroWalking = false
    private var scroll = 0f
    /** Le chemin déjà parcouru pendant la marche en cours. */
    private var walked = 0f
    /** La tenue de la guerrière (boss de la Prairie) : elle en change à chaque combat, quand elle arrive ([RpgArt.nextDress]). */
    private var dress = 0
    private var bossComing = false
    private var foeArriving = false
    /**
     * Le chrono de la bande quand le combat a commencé ([metAt] : la transformation du loup-garou part de là), et quand
     * le second dessin du monstre a pris la place du premier ([shiftAt], -1 : pas encore ; l'épée du chevalier s'enchante
     * à partir de là). [introFrom] : celui des deux que suit le dessin montré.
     */
    private var metAt = 0f
    private var shiftAt = -1f
    private var introFrom = 0f
    /** Depuis combien de temps le monstre a reçu un coup critique : celui qui a une pose « touché » la joue. */
    private var foeHurt = 9f

    private class Fx { var life = 0f; var span = 1f; var x = 0f; var y = 0f; var vx = 0f; var vy = 0f
        var text = ""; var color = 0; var scale = 1; var sprite: PxSprite? = null; var gravity = 0f
        /** Un dessin plus fin que la bande (une pierre runique) : il vole sur la couche fine. */
        var fine = false
        /** Un chiffre en grand (un coup critique, un gros butin) : plus gros, il tremble en jaillissant. */
        var big = false
        /** Les couleurs d'un chiffre (du sombre au clair, une rampe de PxVfx) ; null : tirées de [color]. */
        var ramp: IntArray? = null }
    private val fx = Array(28) { Fx() }
    private class Burst { var anim: PxAnim? = null; var t = 1f; var span = 1f; var x = 0; var y = 0; var foot = false }
    private val bursts = Array(10) { Burst() }
    /** Les effets dessinés en code : l'impact d'un coup, l'étoile d'un critique, l'éclat d'un sort. */
    private val vfx = PxVfx(18)
    /**
     * Les effets des coups au toucher, à part ([RpgTapShapes]) : une série rapide n'efface pas les sorts ni les
     * critiques, et un tourbillon qui dure garde sa place.
     */
    private val tapVfx = PxVfx(14)
    /** Le rang du toucher en cours dans sa série (des coups à moins de [COMBO_GAP] l'un de l'autre). */
    private var tapCombo = 0
    /** La forme qui dure posée sur le monstre ([PxVfx.vortex]…) : son numéro (-1 sans) et son rang dans [RpgTapShapes]. */
    private var lastingFx = -1
    private var lastingKind = -1
    /** La forme du combat en cours quand le joueur a choisi « au hasard » ([RpgTapShapes.RANDOM]) : retirée à chaque monstre tué. */
    private var rolledShape = -1
    private val vfxLight = IntArray(4)
    private var levelGlow = 0f
    private var hasBetter = false
    /** Une Mythique arrivée depuis la dernière visite du sac : le bouton du sac brûle d'un halo rouge (à la place de la flèche). */
    private var newMythic = false
    private var mythicSpark = 0f

    /** Le résumé du retour, montré jusqu'au premier toucher ; [reportClock] est la durée déjà mise en mots. */
    var report: RpgReport? = null
    var reportClock = ""

    /** Le décor montré ; [incoming], celui qui arrive par la droite ; [aside], le caveau et le cimetière. */
    private var scenery = RpgBackdrop(art)
    private var incoming = RpgBackdrop(art)
    private val aside = RpgBackdrop(art)
    /**
     * La pénombre du décor dessiné à cette image, pour les personnages ; pendant qu'un décor arrive, [castAfter] celle
     * du nouveau, à droite de la jonction, avec un fondu de [castSpan] colonnes à partir de [castFrom].
     */
    private var castNow = 0
    private var castAfter = 0
    private var castFrom = 0
    private var castSpan = 0
    /** Le décor montré (son allure) ; celui qui arrive, null s'il n'y en a pas, et quand sa jonction est partie du bord droit. */
    private var shownLook: RpgArt.WorldLook? = null
    private var comingLook: RpgArt.WorldLook? = null
    private var seamFrom = 0f
    /** Le décor qui arrive, dessiné à part avant d'être raccordé (sa bande ; ses couches dessous restent les siennes). */
    private var mix: PxScreen? = null

    init { refreshBag() }

    fun resize(width: Int, height: Int) {
        // Chaque écran ne réserve que sa hauteur (pas les 800 lignes d'office du moteur pixel) : refait s'il grandit.
        if (width != w || height > screen.maxH) screen = PxScreen(width, height, height) else screen.resize(height)
        w = width; h = height
        ground = h - 12
        layout()
    }

    /** Le héros se bat aux deux tiers de la bande, comme avant : le monstre arrive de la droite. Le joueur peut l'avoir déplacé. */
    private fun layout() {
        val st = engine.state
        heroX = heroHome() + st.heroShift
        // Déplacé par le joueur, il reste entre le bord gauche et la place du monstre.
        if (st.heroShift != 0) heroX = heroX.coerceIn(minOf(HERO_MIN, heroHome()), maxOf(w - FOE_MIN, heroHome()))
    }

    /** Où se tient le héros tant que le joueur ne l'a pas déplacé. */
    private fun heroHome(): Int = minOf((w * HERO_AT).roundToInt(), w - FOE_ROOM).coerceAtLeast(40)

    /** À rappeler quand le sac ou l'équipement a changé hors de la bande (fiches). */
    fun refreshBag() {
        val st = engine.state
        // Seules les pièces arrivées depuis la dernière visite du sac comptent : une pièce vue et laissée ne clignote plus.
        // La pièce encore dans la roulette de l'antre attend d'en être sortie.
        hasBetter = st.bag.any { it.id > st.bagSeen && it !== engine.rolling && engine.isBetter(it) }
        newMythic = st.bag.any { it.id > st.bagSeen && it !== engine.rolling && it.rarity.ordinal >= MYTHIC }
        refreshLook()
    }

    /** Le héros change d'habit, de tenue ou d'apparence (le bouton ♂/♀) : son dessin est refait. */
    private fun refreshLook() {
        val st = engine.state
        if (lookSex == st.sex && look.matches(st)) return
        lookSex = st.sex
        look = art.hero(st, lookSex)
        // Les dessins d'avant ne servent plus : rien ne doit les retenir (ceux de Shaia pèsent lourd).
        contacts.clear()
        chosen = null; chosenN = Int.MIN_VALUE; actAnim = null
    }

    /** Un toucher, en pixels du jeu. Rend [BAG], [MAP] ou [SHOP] (dans l'ordre de la colonne) s'il vise un bouton : c'est alors à l'écran d'ouvrir la fiche. */
    fun tap(x: Float, y: Float): Int {
        if (report != null) { report = null; return 0 }
        // L'équipe se range : un seul bouton, la coche, qui valide ; le reste de la bande sert à tirer les compagnons.
        if (arranging) {
            if (x >= w - BUTTONS && y < 1 + buttonStep()) { arranging = false; return DONE }
            return 0
        }
        // Les boutons, en colonne le long du bord droit : la zone de toucher déborde un peu de leur image, pour le doigt.
        // Avec un seul bouton (options), seul le sac reste ; la carte des décors attend le premier décor gagné.
        val buttons = buttonCount()
        if (x >= w - BUTTONS && y < 1 + buttons * buttonStep()) {
            val k = (y / buttonStep()).toInt().coerceIn(0, buttons - 1)
            return if (k == 0) BAG else if (k == buttons - 1) SHOP else MAP
        }
        // Le bouton invisible du coin haut gauche : la ligne des ressources passe de l'or seul au détail complet, et inversement.
        if (x < SWITCH_W && y < SWITCH_H) { goldOnly = !goldOnly; return 0 }
        // Le portail d'un étage bonus, au loin dans le décor : le toucher y fait entrer. Il passe avant tout ce qui est
        // devant lui (le héros, les compagnons, le coffre : sa demande du 28/11/2026), de son haut jusqu'au bas de la bande.
        val b = scenery
        if (b.portalFoot > b.portalTop && x >= b.portalMid - PORTAL_REACH && x <= b.portalMid + PORTAL_REACH &&
            y >= b.portalTop - PORTAL_MARGIN && engine.enterPortal()) {
            // Touché : il s'illumine d'un tourbillon et d'étoiles, pour que le joueur voie que c'est pris.
            val cy = (b.portalTop + b.portalFoot) / 2f
            vfx.spiral(b.portalMid.toFloat(), cy, PxRamps.ARCANE, 1.3f, arms = 3)
            vfx.twinkle(b.portalMid.toFloat(), cy, PxVfx.GOLD, 1.2f, delay = .15f)
            return 0
        }
        // Le coffre qui passe au bas de la bande : le toucher lance le combat contre le mimic.
        if (engine.chest >= 0f && y >= h - CHEST_TALL && x >= chestX() - CHEST_REACH && x <= chestX() + CHEST_REACH && engine.catchChest()) return 0
        // Un compagnon touché (celui du dessus s'ils se chevauchent ; le toucher compte aussi comme un coup de main) :
        // la villageoise allume ou range sa lanterne, le chat miaule, les autres jouent ou non leur geste d'attaque.
        touched(x, y)?.let { key ->
            val st = engine.state
            when {
                key == "lady" -> st.lantern = !st.lantern
                key == CAT && catShown() -> if (fullCat()) cat.poke() else catLite.poke()
                key in st.palQuiet -> st.palQuiet -= key
                else -> st.palQuiet += key
            }
        }
        helpTap()
        return 0
    }

    /** Un coup de main au combat (un toucher n'importe où sur la page). */
    fun helpTap() {
        engine.tap()
    }

    /**
     * Le moment où l'épée touche, en secondes depuis le début du coup [anim] : l'image où le dessin s'étend le plus loin
     * vers le monstre (à droite), dans l'ordre où [fighter] montre les images sur [SLASH_TIME]. Compté une fois par dessin.
     */
    private fun contact(anim: PxAnim): Float = reach(anim) * slashSpan(anim)

    /** Où en est le coup [anim] quand l'épée touche, de 0 (début) à 1 (fin). */
    private fun reach(anim: PxAnim): Float = contacts.getOrPut(anim) {
        val shown = anim.frames.size - 2
        if (shown <= 0) return@getOrPut 0f
        var best = 1; var reach = -1
        for (j in 1..shown) {
            val sp = anim.frames[j]
            var right = -1
            for (y in 0 until sp.h) for (x in sp.w - 1 downTo right + 1) if (sp.px[y * sp.w + x] ushr 24 != 0) { right = x; break }
            if (right > reach) { reach = right; best = j }
        }
        (best - 1).toFloat() / shown
    }

    /**
     * Un coup de Shaia (dessin plus fin que la bande) : joué à sa vitesse, jamais accéléré. Si le précédent n'est pas
     * fini, il va au bout et ce coup-ci n'a que son impact (tout de suite) ; sinon un nouveau dessin est tiré.
     * Rend le temps jusqu'à l'impact.
     */
    private fun startAct(): Float {
        val now = actAnim
        if (now != null && time - actStart < actSpan(now)) return 0f
        strikes++
        val a = slashFor(strikes)
        actAnim = a; actStart = time
        return reach(a) * actSpan(a)
    }

    /** La durée d'un coup de Shaia, à la cadence de ses dessins. */
    private fun actSpan(anim: PxAnim): Float = (anim.frames.size - 1) / FINE_SLASH_FPS

    /**
     * Combien de temps dure le coup [anim] du héros : [SLASH_TIME] pour un héros de la bande ; pour un dessin plus fin
     * (Shaia, dont certains coups ont dix-huit images), le temps de ses images, borné, et toujours fini avant le coup
     * suivant.
     */
    private fun slashSpan(anim: PxAnim): Float {
        if (!look.paced) return SLASH_TIME
        val gap = (1.0 / engine.stats.speed).toFloat() * .95f
        return ((anim.frames.size - 1) / FINE_SLASH_FPS).coerceIn(SLASH_TIME, FINE_SLASH_MAX).coerceAtMost(maxOf(SLASH_TIME, gap))
    }

    /**
     * Le dessin du coup [n] du héros, tiré une fois pour toutes. Chez Shaia, les coups spéciaux viennent une fois sur
     * cinq, plus souvent face à un boss, et plus encore juste après que le joueur a touché la bande pour aider.
     */
    private fun slashFor(n: Int): PxAnim {
        if (chosenN == n) chosen?.let { return it }
        val boss = engine.foe.boss || engine.mimic
        val helped = time - lastTap < TAP_BOOST_TIME
        val special = when {
            boss && helped -> SPECIAL_BOSS_TAP
            helped -> SPECIAL_TAP
            boss -> SPECIAL_BOSS
            else -> SPECIAL_BASE
        }
        return look.slashOf(n, special).also { chosenN = n; chosen = it }
    }
    private val contacts = java.util.IdentityHashMap<PxAnim, Float>()

    /**
     * L'effet d'un coup au toucher en ([x], [y]) sur le monstre aux pieds en ([midX], [feet]), dans la forme choisie :
     * une forme qui dure se pose au premier coup de la série puis grossit à chacun ; une forme ponctuelle repart à
     * chaque coup, plus grosse au fil de la série.
     */
    private fun tapEffect(x: Float, y: Float, midX: Float, feet: Float, ramp: IntArray) {
        val s = engine.state
        if (s.tapShape == RpgTapShapes.RANDOM && rolledShape < 0) rolledShape = RpgTapShapes.roll(s.tapShapesOwned, -1)
        val k = RpgTapShapes.chosen(s.tapShape, s.tapShapesOwned, rolledShape)
        if (lastingKind != k) stopLasting()
        if (!RpgTapShapes.lasting(k)) { RpgTapShapes.burst(tapVfx, k, x, y, midX, feet, heroX.toFloat(), ramp, tapCombo); return }
        val grow = RpgTapShapes.grow(tapCombo)
        val feet = if (RpgTapShapes.onFloor(k)) h.toFloat() else feet
        if (lastingFx >= 0 && tapVfx.alive(lastingFx)) { tapVfx.move(lastingFx, midX, feet); tapVfx.resize(lastingFx, RpgTapShapes.base(k) * grow) }
        else { lastingFx = RpgTapShapes.start(tapVfx, k, midX, feet, ramp, grow); lastingKind = k }
    }

    /** La forme qui dure s'éteint (la série de touchers est finie, ou une autre forme est choisie). */
    private fun stopLasting() {
        if (lastingFx >= 0) tapVfx.stop(lastingFx)
        lastingFx = -1; lastingKind = -1
    }

    /** Le rang du prochain coup au toucher dans les couleurs choisies ([RpgTapColors]). */
    private var tapTurn = 0

    /** Le défilement quand le portail en cours est entré dans la bande (NaN : pas de portail). */
    private var portalFrom = Float.NaN

    /** La ligne des ressources en haut à gauche : l'or seul, ou le détail complet (le minerai, la poussière). */
    var goldOnly = false

    fun frame(dt: Float) {
        time += dt
        engine.step(dt)
        layout()
        // Le bouton ♂/♀ : l'autre apparence, tout de suite (l'habit et la tenue, eux, passent par [refreshBag]).
        if (engine.state.sex != lookSex) refreshLook()
        // Le décor et le monstre avancent d'un seul tenant : le monstre est posé sur le chemin, il ne glisse jamais dessus.
        if (engine.phase == RpgEngine.Phase.WALK) {
            val done = walkTotal() * walkShare((engine.phaseTime / engine.walkTime()).coerceIn(0f, 1f))
            // Une marche neuve a commencé sans passer par un combat (retour d'absence, « Descendre ») : le décor ne recule pas.
            if (done < walked) walked = 0f
            scroll += done - walked; walked = done
        } else if (walked > 0f) { scroll += walkTotal() - walked; walked = 0f }
        // Un boss qui arrive : la guerrière change de tenue à chaque combat.
        val coming = engine.phase == RpgEngine.Phase.WALK && foeNow().boss && !engine.mimic
        if (coming && !bossComing) dress = RpgArt.nextDress(dress, Random.nextInt())
        bossComing = coming
        // Chaque monstre qui arrive a tiré son dessin (RpgEngine.foePick) : le bestiaire compte chacun à part.
        val arriving = engine.phase == RpgEngine.Phase.WALK
        if (!arriving && foeArriving) metAt = time
        foeArriving = arriving
        // Le chat vit sa vie dans son coin, sans suivre la marche de l'équipe.
        if (catShown()) {
            if (fullCat()) { cat.coat = art.catCoat(wornSkin(CAT)); cat.step(dt, arriving, !arriving && !engine.mimic && engine.foe.boss) }
            else { catLite.look = art.palLook(wornSkin(CAT)); catLite.step(dt) }
        }
        if (healGlow > 0f) healGlow -= dt
        foeHurt += dt
        consume()
        for (f in fx) if (f.life > 0f) { f.life -= dt; f.x += f.vx * dt; f.y += f.vy * dt; f.vy += f.gravity * dt }
        for (f in bursts) if (f.t < f.span) f.t += dt
        vfx.update(dt)
        // La série de touchers s'arrête : les formes qui durent s'éteignent.
        if (time - lastTap > COMBO_GAP) stopLasting()
        tapVfx.update(dt)
        stepDrops(dt)
        if (levelGlow > 0f) levelGlow -= dt
        draw()
    }

    // ── Ce qui vient de se passer ─────────────────────────────────────────────────────────────

    private fun spawn(): Fx { var best = fx[0]; for (f in fx) { if (f.life <= 0f) return f; if (f.life < best.life) best = f }; return best }

    /** Un chiffre de dégâts ou de soin (coups, brûlure, foudre, épines, coups reçus, soins) : seulement si le joueur les veut ([RpgState.damageText]). */
    private fun hit(s: String, x: Float, y: Float, color: Int, scale: Int = 1, span: Float = .7f, ramp: IntArray? = null) {
        if (engine.state.damageText) text(s, x, y, color, scale, span, ramp)
    }

    /** Un chiffre de butin (or d'un monstre, du mimic, lot d'un monstre à aura) : seulement si le joueur les veut ([RpgState.lootText]). */
    private fun gain(s: String, x: Float, y: Float, color: Int, scale: Int = 1, span: Float = .7f) {
        if (engine.state.lootText) text(s, x, y, color, scale, span)
    }

    /**
     * Un chiffre qui jaillit (28/11/2026) : il part en arc d'un côté puis de l'autre, retombe un peu, et se dessine sur
     * la couche de l'interface ([numberSprite]). Ceux qui sortent presque ensemble se décalent vers le haut.
     */
    private fun text(s: String, x: Float, y: Float, color: Int, scale: Int = 1, span: Float = .7f, ramp: IntArray? = null) {
        val f = spawn()
        numStreak = if (time - numLast < NUM_STACK_TIME) (numStreak + 1) % NUM_STACK else 0
        numLast = time
        numSide = -numSide
        val big = scale > 1
        f.life = span; f.span = span; f.x = x; f.y = y - numStreak * NUM_STACK_GAP
        f.vx = numSide * (NUM_DRIFT + (numStreak * 3 % 5)); f.vy = if (big) -NUM_JUMP * 1.15f else -NUM_JUMP; f.gravity = NUM_FALL
        f.text = s; f.color = color; f.ramp = ramp; f.scale = scale; f.sprite = null; f.fine = false; f.big = big
    }

    private var numLast = -1f
    private var numStreak = 0
    private var numSide = 1f

    /** Les chiffres déjà faits, par texte et couleur : un coup redonne souvent le même nombre. */
    private val numbers = object : LinkedHashMap<Long, PxSprite>(64, .75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Long, PxSprite>?) = size > 96
    }

    /**
     * Le chiffre [s], prêt pour la couche de l'interface : chaque lettre de la police de la bande prend un dégradé
     * (clair en haut, sombre en bas), puis un trait noir tout autour. Ses couleurs : les trois plus claires de [ramp]
     * (celle de l'effet du coup), ou à défaut tirées de [color].
     */
    private fun numberSprite(s: String, color: Int, ramp: IntArray?): PxSprite {
        val key = s.hashCode().toLong() shl 32 or ((ramp?.contentHashCode() ?: color).toLong() and 0xFFFFFFFFL)
        numbers[key]?.let { return it }
        val text = font.prepare(s)
        val t = draft
        val tw = (font.width(text) + 2).coerceAtMost(t.w)
        t.clear(0)
        t.text(font, text, 1, 1, PxPal.WHITE)
        val white = (color shr 16 and 255) + (color shr 8 and 255) + (color and 255) > 690
        val n = ramp?.size ?: 0
        val top = if (ramp != null) ramp[n - 1] else mixed(color, PxPal.WHITE, if (white) 1f else .6f)
        val mid = if (ramp != null) ramp[n - 2] else if (white) NUM_WHITE_MID else color
        val low = if (ramp != null) ramp[n - 3] else if (white) NUM_WHITE_LOW else mixed(color, PxPal.BLACK, .38f)
        val px = IntArray(tw * LABEL_H)
        for (y in 0 until LABEL_H) for (x in 0 until tw) if (t.buf[y * t.w + x] != 0) {
            val r = y - 1
            px[y * tw + x] = if (r <= 2) top else if (r <= 4) mid else low
        }
        val out = px.copyOf()
        // Un chiffre sombre (une lame noire) se cerne de clair, pour se lire sur la nuit comme sur le jour.
        val rim = if ((top shr 16 and 255) * 299 + (top shr 8 and 255) * 587 + (top and 255) * 114 < 110_000) NUM_LIGHT_RIM else PxPal.BLACK
        for (y in 0 until LABEL_H) for (x in 0 until tw) if (px[y * tw + x] == 0) {
            var edge = false
            for (dy in -1..1) for (dx in -1..1) {
                val xx = x + dx; val yy = y + dy
                if (xx in 0 until tw && yy in 0 until LABEL_H && px[yy * tw + xx] != 0) edge = true
            }
            if (edge) out[y * tw + x] = rim
        }
        return PxSprite(tw, LABEL_H, out).also { numbers[key] = it }
    }

    /** [a] mêlée de [b] pour la part [k] (0 : [a], 1 : [b]), opaque. */
    private fun mixed(a: Int, b: Int, k: Float): Int {
        fun ch(sh: Int) = ((a shr sh and 255) + ((b shr sh and 255) - (a shr sh and 255)) * k).toInt().coerceIn(0, 255)
        return (0xFF shl 24) or (ch(16) shl 16) or (ch(8) shl 8) or ch(0)
    }

    private fun fly(sprite: PxSprite, x: Float, y: Float, toX: Float, toY: Float, span: Float = .7f, gravity: Float = 260f,
                    fine: Boolean = false) {
        val f = spawn()
        f.life = span; f.span = span; f.x = x; f.y = y; f.gravity = gravity
        f.vx = (toX - x) / span; f.vy = (toY - y) / span - f.gravity * span / 2f
        f.text = ""; f.sprite = sprite; f.fine = fine
    }

    // ── Le butin qui tombe ────────────────────────────────────────────────────────────────────

    /**
     * Une pièce qui vient de tomber (24/11/2026) : sur la couche de l'interface, à la finesse de l'écran. Elle sort du
     * monstre toute petite, grandit jusqu'à sa taille en sautant, puis file dans le sac en rapetissant. Une pièce
     * Épique, Légendaire ou Mythique se présente d'abord au-dessus du monstre, plus grande, devant un médaillon de sa
     * couleur, des rayons qui tournent, des ondes et des étincelles (couche fine), le nom de sa rareté dessous, pendant
     * [hold] secondes ([SHOW_HOLD]). Les pièces tombées ensemble partent l'une après l'autre ; deux présentations ne se
     * chevauchent pas. [t] : le temps depuis son départ (négatif tant qu'elle attend son tour).
     */
    private class Drop { var sprite: PxSprite? = null; var rarity = 0; var hold = 0f; var t = 0f; var x = 0f; var y = 0f; var scrap = false }
    private val drops = Array(12) { Drop() }
    /** Les noms des raretés, écrits sous une belle pièce (RpgBandView les donne, dans la langue de l'appli). */
    var rarityNames: Array<String> = emptyArray()
    /** Le mot posé au-dessus d'un monstre qui vient d'être découvert ([RpgEngine.isNewFoe]) ; vide : rien. */
    var newWord: String = ""
        set(v) { if (v != field) { field = v; newLabel = null } }
    private var newLabel: PxSprite? = null
    /** Les quatre tons de chaque rareté (du plus sombre au plus clair), pour le médaillon et ses rayons. */
    private val rarityRamps = Array(RpgArt.RARITY.size) { r -> PxPal.RAMPS.getValue(RpgArt.RARITY[r]).let { IntArray(4) { i -> PxPal.of(it[i]) } } }
    private val rarityLabels = arrayOfNulls<PxSprite>(RpgArt.RARITY.size)

    private fun total(d: Drop) = if (d.scrap) POP + SHATTER else if (d.hold > 0f) SHOW_POP + d.hold + TO_BAG else POP + HANG + TO_BAG

    private fun drop(sp: PxSprite, rarity: Int, x: Float, y: Float, scrap: Boolean = false) {
        val hold = if (scrap) 0f else SHOW_HOLD.getOrElse(rarity) { 0f }
        var wait = 0f
        for (o in drops) if (o.sprite != null) {
            // Après la présentation en cours ; sinon, juste après celles qui attendent encore leur tour.
            if (hold > 0f && o.hold > 0f) wait = maxOf(wait, total(o) - o.t)
            if (o.t <= 0f) wait = maxOf(wait, -o.t + STAGGER)
        }
        val d = drops.firstOrNull { it.sprite == null } ?: drops.maxBy { it.t }
        d.sprite = outlined(sp); d.rarity = rarity; d.hold = hold; d.x = x; d.y = y; d.t = -wait; d.scrap = scrap
    }

    /** Une belle pièce se présente au-dessus du monstre qui l'a lâchée (sans déborder de la bande ni passer sous les boutons). */
    private fun showX(d: Drop) = d.x.coerceIn(SHOW_ICON * .7f, w - BUTTONS - SHOW_ICON * .7f)
    private fun showY() = h * .44f
    private fun bagX() = (w - 3 - COLUMN / 2).toFloat()
    private fun bagY() = 9f
    private fun ramp(r: Int) = PxVfx.tint(RpgArt.rarityColor(r))

    /** Le halo rouge du sac ([newMythic]) : la silhouette du sac élargie de trois points, rouge vif au bord du sac, sombre au loin. */
    private var redHaloOf: PxSprite? = null
    private var redHaloSprite: PxSprite? = null
    private fun redHalo(bag: PxSprite): PxSprite {
        if (redHaloOf === bag) redHaloSprite?.let { return it }
        val m = 3
        val t = PxScreen(bag.w + 2 * m, bag.h + 2 * m, bag.h + 2 * m)
        t.clear(0)
        val tones = intArrayOf(0xFF5A0F1E.toInt(), 0xFFB0202E.toInt(), 0xFFFF4A3A.toInt())
        for (ring in m downTo 1) for (dy in -ring..ring) for (dx in -ring..ring)
            if (dx * dx + dy * dy <= ring * ring + 1) t.blit(bag, m + dx, m + dy, tones[m - ring])
        return PxSprite(t.w, t.h, t.buf.copyOf(t.w * t.h)).also { redHaloOf = bag; redHaloSprite = it }
    }

    private fun stepDrops(dt: Float) {
        // Les étincelles rouges du sac, de loin en loin.
        if (newMythic) {
            mythicSpark -= dt
            if (mythicSpark <= 0f) {
                mythicSpark = .35f + Random.nextFloat() * .3f
                vfx.twinkle(bagX() + (Random.nextFloat() - .5f) * 12f, bagY() + (Random.nextFloat() - .5f) * 10f, RED_RAMP, .45f)
            }
        }
        for (d in drops) {
            if (d.sprite == null) continue
            val before = d.t
            d.t += dt
            // Elle sort du monstre : une étincelle à sa couleur à partir de Rare.
            if (before < 0f && d.t >= 0f && d.rarity >= 2) vfx.twinkle(d.x, d.y - 6f, ramp(d.rarity), .6f)
            // Elle arrive au milieu de la bande : l'éclat de sa rareté.
            if (d.hold > 0f && before < SHOW_POP && d.t >= SHOW_POP) reveal(d)
            if (d.t >= total(d) && d.scrap) {
                // Démontée dès sa chute : elle éclate en poussière, qui file au compteur.
                val y = d.y - POP_RISE
                vfx.puff(d.x, y, if (d.rarity >= 2) ramp(d.rarity) else PxRamps.STEEL, .7f)
                loot(DUST_LOOT, d.x, y, 3)
                d.sprite = null
            } else if (d.t >= total(d)) {
                // Dans le sac : une petite étoile sur le bouton.
                if (d.rarity >= 2) vfx.twinkle(bagX(), bagY(), ramp(d.rarity), if (d.hold > 0f) .9f else .5f)
                d.sprite = null
            }
        }
    }

    /** L'éclat d'une belle pièce qui se pose au-dessus du monstre : plus fort à chaque rareté. */
    private fun reveal(d: Drop) {
        val r = d.rarity
        val x = showX(d); val y = showY()
        val ramp = ramp(r)
        when (r) {
            3 -> { vfx.sigil(x, y, PxRamps.ARCANE, .9f); vfx.twinkle(x, y - 10f, ramp, 1f, delay = .1f) }
            4 -> { vfx.crit(x, y, ramp, 1.5f, dir = 0, rays = false); vfx.firework(x, y - 14f, ramp, .9f, delay = .15f) }
            else -> {
                vfx.blast(x, y, ramp, 1.9f); vfx.crit(x, y, ramp, 1.3f, dir = 0, delay = .06f, rays = false)
                vfx.confetti(x, y - 16f, 1.1f, delay = .2f); vfx.spiral(x, y + 4f, ramp, 1.1f, arms = 4, flat = .5f)
            }
        }
    }

    private fun easeOut(u: Float) = 1f - (1f - u) * (1f - u)
    /** Une montée qui dépasse un peu son but puis s'y pose : le petit saut de la pièce qui sort. */
    private fun easeBack(u: Float): Float { val c = 1.7f; val v = u - 1f; return 1f + (c + 1f) * v * v * v + c * v * v }

    private fun drawDrop(d: Drop) {
        val sp = d.sprite ?: return
        if (d.t < 0f) return
        val p = hud.px
        val side = maxOf(sp.w, sp.h).toFloat()
        // Sa taille d'arrivée (en pixels de l'écran par point), et celle, entière et nette, de sa présentation.
        val base = maxOf(1, Math.round(LOOT_ICON * p / side)).toFloat()
        val shown = maxOf(1, Math.round(SHOW_ICON * p / side)).toFloat()
        var x: Float; var y: Float; val k: Float
        if (d.hold <= 0f) {
            if (d.t < POP) {
                val u = d.t / POP
                x = d.x; y = d.y - POP_RISE * easeOut(u); k = base * (.12f + .88f * easeBack(u))
            } else if (d.scrap || d.t < POP + HANG) {
                // Elle tremble un instant avant d'éclater.
                // (une pièce gardée flotte un instant ; une démontée tremble avant d'éclater)
                x = d.x + if (d.scrap) sin(d.t * 70f) * .6f else 0f; y = d.y - POP_RISE + if (d.scrap) 0f else sin((d.t - POP) * 9f) * .8f; k = base
            } else {
                val u = ((d.t - POP - HANG) / TO_BAG).coerceIn(0f, 1f); val e = u * u
                x = d.x + (bagX() - d.x) * e; y = d.y - POP_RISE + (bagY() - d.y + POP_RISE) * e - sin(u * PI) * 10f
                k = base * (1f - .45f * e)
            }
        } else {
            val sx = showX(d); val sy = showY()
            val held = d.t - SHOW_POP
            if (d.t < SHOW_POP) {
                val u = d.t / SHOW_POP; val e = easeOut(u)
                x = d.x + (sx - d.x) * e; y = d.y + (sy - d.y) * e - sin(u * PI) * 14f
                k = base * .12f + (shown - base * .12f) * easeBack(u)
            } else if (held < d.hold) {
                x = sx; y = sy + sin(held * 4f) * 1.2f; k = shown
                halo(d, held)
                rarityLabel(d.rarity)?.let { hud.center(it, (sx * p).roundToInt(), ((sy + SHOW_ICON / 2f + 6f) * p).roundToInt(), textK()) }
            } else {
                val u = ((held - d.hold) / TO_BAG).coerceIn(0f, 1f); val e = u * u
                x = sx + (bagX() - sx) * e; y = sy + (bagY() - sy) * e - sin(u * PI) * 8f
                k = shown + (base * .55f - shown) * e
            }
        }
        hud.center(sp, (x * p).roundToInt(), (y * p).roundToInt(), k)
    }

    /** « Nouveau ! » en or, cerné de noir (null tant que la vue n'a pas donné le mot). */
    private fun newTag(): PxSprite? {
        newLabel?.let { return it }
        if (newWord.isEmpty()) return null
        val text = font.prepare(newWord)
        val t = PxScreen(font.width(text) + 2, LABEL_H, LABEL_H)
        t.clear(0)
        for (dy in -1..1) for (dx in -1..1) if (dx != 0 || dy != 0) t.text(font, text, 1 + dx, 1 + dy, PxPal.BLACK)
        t.text(font, text, 1, 1, PxPal.YELLOW)
        return PxSprite(t.w, t.h, t.buf.copyOf(t.w * t.h)).also { newLabel = it }
    }

    /** Le nom de la rareté [r], à sa couleur, cerné de noir. */
    private fun rarityLabel(r: Int): PxSprite? {
        rarityLabels[r]?.let { return it }
        val name = rarityNames.getOrNull(r) ?: return null
        val text = font.prepare(name)
        val t = PxScreen(font.width(text) + 2, LABEL_H, LABEL_H)
        t.clear(0)
        for (dy in -1..1) for (dx in -1..1) if (dx != 0 || dy != 0) t.text(font, text, 1 + dx, 1 + dy, PxPal.BLACK)
        t.text(font, text, 1, 1, rarityRamps[r][3])
        return PxSprite(t.w, t.h, t.buf.copyOf(t.w * t.h)).also { rarityLabels[r] = it }
    }

    /**
     * Derrière une belle pièce présentée ([held] secondes depuis qu'elle s'est posée), sur sa couche ([over]) : un médaillon
     * sombre cerclé de sa couleur, des rayons longs et courts qui tournent, des ondes qui partent, des étincelles en
     * orbite. Plus de rayons, d'ondes et d'étincelles à chaque rareté. Tout s'ouvre en un quart de seconde et se
     * referme juste avant qu'elle parte.
     */
    private fun halo(d: Drop, held: Float) {
        if (!overed) return
        val f = over ?: return
        val kf = f.w.toFloat() / w
        val ramp = rarityRamps[d.rarity]
        val r = d.rarity - 2
        val open = minOf(held * 4f, (d.hold - held) * 6f, 1f).coerceAtLeast(0f)
        if (open <= 0f) return
        val ix = showX(d) * kf; val iy = showY() * kf
        val rad = minOf(SHOW_ICON * .55f, h * .24f) * kf * open
        // Les rayons, derrière tout.
        val n = 6 + 4 * r
        for (i in 0 until n) {
            val a = i * 2f * PI / n + time * (.5f + .1f * r)
            val reach = rad * (if (i and 1 == 0) 2.1f + .25f * r else 1.55f) + sin(time * 3f + i) * kf
            val c = cos(a); val si = sin(a)
            f.line((ix + c * rad).roundToInt(), (iy + si * rad).roundToInt(), (ix + c * reach).roundToInt(), (iy + si * reach).roundToInt(),
                ramp[if (i and 1 == 0) 3 else 2])
        }
        // Les ondes.
        for (j in 0 until r) {
            var a = held - j * .35f
            if (a < 0f) continue
            a %= 1.05f
            f.ring(ix, iy, rad + a * rad * 1.7f, ramp[if (a < .5f) 3 else 2], dotted = a > .55f)
        }
        // Le médaillon.
        f.disc(ix, iy, rad, ramp[0])
        f.ring(ix, iy, rad, ramp[2])
        f.ring(ix, iy, rad - kf, ramp[1], dotted = true)
        // Les étincelles en orbite, un peu aplaties.
        val sparks = 4 + 3 * r
        val dot = maxOf(1, kf.roundToInt())
        for (i in 0 until sparks) {
            val a = time * (1.1f + (i % 3) * .35f) * (if (i and 1 == 0) 1f else -1f) + i * 1.9f
            val rr = rad * (1.25f + (i % 4) * .2f)
            val sx = (ix + cos(a) * rr).roundToInt(); val sy = (iy + sin(a) * rr * .65f).roundToInt()
            f.rect(sx, sy, dot, dot, if (i % 3 == 0) PxPal.WHITE else ramp[3])
        }
    }

    /** Une animation d'effet jouée une fois : coup d'épée, impact, nuage d'un monstre vaincu, foudre. */
    private fun burst(anim: PxAnim, x: Int, y: Int, span: Float, foot: Boolean = false) {
        var best = bursts[0]
        for (f in bursts) { if (f.t >= f.span) { best = f; break }; if (f.span - f.t < best.span - best.t) best = f }
        best.anim = anim; best.x = x; best.y = y; best.t = 0f; best.span = span; best.foot = foot
    }

    /**
     * Le sort d'un set complet (28/11/2026) : ses effets ([RpgSetLooks.FX]), l'un après l'autre, sur le monstre (en
     * ([hx], [hy]), un point de son corps) pour des dégâts, sur le héros pour un soin ou un bouclier ; plus grands pour
     * un sort lent. Son chiffre prend la couleur du set.
     */
    private fun spell(set: Int, value: Double, foeMid: Float, foeTop: Float, hx: Float, hy: Float) {
        val def = RpgSets.ALL[set]
        val fx = RpgSetLooks.FX[set]
        val self = def.spell == RpgSpell.HEAL || def.spell == RpgSpell.WARD
        val size = when { def.every >= 8f -> 1.4f; def.every >= 4f -> 1.15f; def.every >= 2f -> 1f; else -> .75f }
        val hero = heroX.toFloat()
        val x = if (self) hero else hx
        val y = if (self) ground - 24f else hy
        var k = 0
        var wait = 0f
        while (k + 2 < fx.size) {
            val ramp = fx[k + 1] as IntArray
            when (fx[k] as String) {
                "bolt" -> vfx.bolt(x + ((time * 37f).toInt() % 17 - 8), 0f, x, y, ramp, size, wait)
                "beam" -> vfx.bolt(hero + 8f, ground - 38f, hx, hy, ramp, size * .8f, wait)
                "wave" -> vfx.wave(hero + 10f, ground - 20f, hx, hy, ramp, size, wait)
                "meteor" -> vfx.meteor(x, y, ramp, size, wait)
                "nova" -> vfx.nova(x, y, ramp, size, wait)
                "blast" -> vfx.blast(x, y, ramp, size, wait)
                "sigil" -> vfx.sigil(x, y, ramp, size, wait)
                "skulls" -> vfx.skulls(x, y, ramp, size, delay = wait)
                "bones" -> vfx.bones(x, y, ramp, size, wait)
                "spiral" -> vfx.spiral(x, ground - 1f, ramp, size, arms = 3, flat = .38f)
                "bubbles" -> vfx.bubbles(x, y, ramp, fx[k + 2] as Int, size, 8, wait)
                "ripple" -> vfx.ripple(x, ground - 1f, ramp, size, wait)
                "firework" -> vfx.firework(x, y, ramp, size, wait)
                "splatter" -> vfx.splatter(x, y, ramp, size, wait)
                "slash" -> vfx.slash(x, y, ramp, size, delay = wait)
                "twinkle" -> vfx.twinkle(x, y - 6f, ramp, size, wait)
                "wisp" -> vfx.wisp(x, y, ramp, size * .7f, life = .5f, speed = 2f, delay = wait)
                "poison" -> vfx.poison(x, ground - 2f, ramp, size, life = 1.2f)
                "vortex" -> vfx.vortex(x, y, ramp, size, life = 1f)
                "crit" -> vfx.crit(x, y, ramp, size, delay = wait)
                "impact" -> vfx.impact(x, y, ramp, size, delay = wait)
                "puff" -> vfx.puff(x, y, ramp, size, wait)
                "confetti" -> vfx.confetti(x, y, size, wait)
                "heal" -> vfx.heal(x, ground.toFloat(), ramp, 18f * size, 40f * size, wait)
            }
            k += 3
            wait += .12f
        }
        val ink = RpgSetLooks.INK[set]
        when (def.spell) {
            RpgSpell.HEAL -> if (value > 0.0) hit("+" + format.short(value), hero, ground - 56f, ink)
            RpgSpell.WARD -> Unit
            else -> hit(format.short(value), foeMid + 6f, foeTop - 20f, ink, 1, .8f, PxVfx.tint(ink))
        }
    }

    private fun consume() {
        val e = engine.events
        if (e.count == 0) return
        val fl = foeLook()
        // Les nombres partent du haut du monstre, mais jamais de sous la ligne des compteurs (un grand boss y monte).
        val foeTop = maxOf(ground + 1 - fl.lift - fl.restH, HUD + 24).toFloat()
        val foeMid = fightX() + fl.restW / 2f
        val foeHeart = ground + 1 - fl.lift - fl.restH / 2
        // Où porte un coup : un point au hasard sur le corps du monstre (le milieu de sa silhouette au repos, sans ses
        // bords), pour que les impacts, les tirs et les sorts se répartissent sur lui au lieu de tomber tous au centre.
        val foeLeft = fightX().toFloat(); val foeFeet = (ground + 1 - fl.lift).toFloat()
        fun hitX() = foeLeft + fl.restW * (HIT_EDGE + Random.nextFloat() * (1f - 2 * HIT_EDGE))
        fun hitY() = foeFeet - fl.restH * (HIT_EDGE + Random.nextFloat() * (1f - 2 * HIT_EDGE))
        for (i in 0 until e.count) when (e.kind[i]) {
            RpgEvents.PAL_HIT -> {
                val p = e.flag[i].coerceIn(0, RpgPals.ALL.size - 1)
                val key = RpgPals.ALL[p].key
                if (RpgPals.ALL[p].role == RpgPalRole.HEAL) {
                    // Dessiné en code, autour de celle qui soigne puis du héros : une ellipse au sol, des lueurs vertes qui
                    // montent en spirale, des traits de lumière, de petites croix ; sa lueur verte éclaire autour d'elle.
                    // Cachée de la bande (l'œil de la taverne), elle ne luit pas : seul le héros reçoit le soin.
                    if (key in drawn) {
                        healGlow = HEAL_GLOW; healer = p
                        val body = art.palLook(shownSkin(key))
                        vfx.heal(palX[p].toFloat(), palFoot[p].toFloat(), PxRamps.JADE, restOf(wornSkin(key)) + 6f,
                            (body.idle.restH * body.fine / RpgArt.TEAM_FINE).toFloat())
                    }
                    vfx.heal(heroX.toFloat(), ground.toFloat(), PxRamps.JADE, 22f, HEAL_HIGH, delay = HEAL_DELAY)
                    if (e.value[i] > 0.0) hit("+" + format.short(e.value[i]), heroX.toFloat(), ground - 58f, PxPal.LIME)
                } else if (key !in drawn) {
                    // Caché de la bande : rien ne part de lui ; ses dégâts s'ajoutent au prochain chiffre du héros, pour
                    // qu'aucun coup ne vienne de nulle part.
                    banked += e.value[i]
                } else {
                    val jitter = ((i * 5 + (time * 60).toInt()) % 9 - 4).toFloat()
                    hit(format.short(e.value[i]), foeMid + jitter, foeTop - 8f, PxPal.PALE)
                    vfx.wisp(hitX(), hitY(), PxVfx.HOT, .35f, life = .25f, speed = 1.6f)
                }
            }
            RpgEvents.PAL_JOIN -> {
                val p = e.flag[i].coerceIn(0, RpgPals.ALL.size - 1)
                val x = (if (palX[p] > 0) palX[p] else heroX - TEAM_BEHIND).toFloat()
                vfx.spiral(x, ground - 1f, PxVfx.GOLD, 1.4f, arms = 3, flat = .38f)
                vfx.twinkle(x, ground - 24f, PxVfx.GOLD, 1f, delay = .3f)
            }
            RpgEvents.TAP_COLOR -> {
                // Une couleur de toucher trouvée : un éclat et des étoiles de cette couleur sur le monstre (l'arme : de l'or).
                val c = RpgTapColors.RAMPS[e.flag[i]] ?: PxVfx.GOLD
                vfx.twinkle(foeMid, foeTop - 6f, c, 1.4f)
                vfx.bubbles(foeMid, foeTop - 6f, c, PxVfx.STAR, 1.2f, 14)
            }
            RpgEvents.TAP_SHAPE -> {
                // Une forme d'effet trouvée : un éclat doré, et la forme elle-même, en or, sur le monstre.
                val k = e.flag[i]
                vfx.twinkle(foeMid, foeTop - 6f, PxVfx.GOLD, 1.4f)
                if (RpgTapShapes.lasting(k)) RpgTapShapes.start(tapVfx, k, foeMid, if (RpgTapShapes.onFloor(k)) h.toFloat() else foeFeet, PxVfx.GOLD, 2f, life = 1.5f)
                else RpgTapShapes.burst(tapVfx, k, foeMid, foeHeart.toFloat(), foeMid, foeFeet, heroX.toFloat(), PxVfx.GOLD, 16)
            }
            RpgEvents.PAL_EGG -> {
                // Un œuf de compagnon (28/11/2026) : un éclat doré, et il vole vers le sac ; il s'ouvre à la taverne.
                vfx.twinkle(foeMid, foeTop - 6f, PxVfx.GOLD, 1.2f)
                fly(art.palEgg(0), foeMid, foeTop, w - 10f, 9f, 1.3f)
            }
            RpgEvents.PAL_SKIN -> vfx.twinkle(heroX.toFloat() - TEAM_BEHIND, ground - 24f, PxVfx.GOLD, 1f)
            RpgEvents.HERO_HIT -> {
                val jitter = ((i * 7 + (time * 60).toInt()) % 9 - 4).toFloat()
                val flag = e.flag[i]
                // Avec les coups des compagnons cachés depuis le dernier chiffre ([banked]).
                val dealt = e.value[i] + banked
                banked = 0.0
                val from = heroX
                // Un coup au toucher prend la couleur suivante parmi celles choisies dans les options (null : celle de l'arme).
                val tapRamp = if (flag == RpgEvents.TAP) RpgTapColors.picked(engine.state.tapColors, engine.state.tapOwned).let { k ->
                    RpgTapColors.RAMPS[k[tapTurn++ % k.size]] } else null
                if (tapTurn > 1_000_000) tapTurn = 0
                if (flag == RpgEvents.TAP) {
                    tapCombo = if (time - lastTap < COMBO_GAP) tapCombo + 1 else 1
                    lastTap = time
                }
                // Le chiffre prend la couleur de l'effet du coup (28/11/2026) : celle de l'arme, ou pour un toucher, la
                // couleur de toucher du moment ; un éclat de la même couleur derrière celui d'un critique.
                val ramp = engine.state.equippedIn(RpgSlot.WEAPON)?.let { art.bladeRamp(it) } ?: PxRamps.STEEL
                when (flag) {
                    RpgEvents.CRIT -> {
                        hit(format.short(dealt) + "!", foeMid + jitter, foeTop - 22f, 0, 2, .8f, ramp); foeHurt = 0f
                        if (engine.state.damageText) vfx.twinkle(foeMid + jitter, foeTop - 22f, ramp, .8f)
                    }
                    RpgEvents.TAP -> hit(format.short(dealt), foeMid + jitter - 8f, foeTop - 12f, 0, 1, .7f, tapRamp ?: ramp)
                    else -> hit(format.short(dealt), foeMid + jitter, foeTop - 16f, 0, 1, .7f, ramp)
                }
                // Le coup d'épée laisse une traînée devant le héros (plus haute sur un coup critique), puis l'impact.
                // Le second habit du héros a déjà sa traînée dans le dessin du coup.
                if (look.ownTrail) Unit
                else if (flag == RpgEvents.CRIT) burst(art.slashFx("fx_slash_up", engine.state), from + 38, ground - 20, .25f)
                else if (flag != RpgEvents.TAP) burst(art.slashFx("fx_slash", engine.state), from + 51, ground - 20, .25f)
                // L'impact, dessiné en code à la couleur de l'arme : une étoile d'or sur un coup critique, plus petit sur un toucher.
                // Il attend que l'épée arrive au bout de son geste ([contact]).
                val hx = hitX(); val hy = hitY()
                val wait = when {
                    flag == RpgEvents.TAP -> 0f
                    look.paced -> startAct()
                    else -> contact(slashFor(strikes + 1))
                }
                when (flag) {
                    RpgEvents.TAP -> tapEffect(hx, hy, foeMid, foeFeet, tapRamp ?: ramp)
                    RpgEvents.CRIT -> vfx.crit(hx, hy, ramp, delay = wait)
                    else -> vfx.impact(hx, hy, ramp, delay = wait)
                }
            }
            RpgEvents.FOE_HIT -> hit(format.short(e.value[i]), heroX.toFloat(), ground - 56f, PxPal.FLAME)
            RpgEvents.KILL -> {
                // Au hasard : le combat suivant aura une autre forme.
                if (engine.state.tapShape == RpgTapShapes.RANDOM) rolledShape = RpgTapShapes.roll(engine.state.tapShapesOwned, rolledShape)
                // Le coup fatal d'un compagnon caché : il n'a plus de chiffre du héros où s'ajouter.
                banked = 0.0
                gain("+" + format.short(e.value[i]), foeMid, foeTop + 2f, PxPal.YELLOW, 1, 1f)
                loot(GOLD_LOOT, foeMid, foeHeart.toFloat(), 3, .8f)
                // Un zombie a sa propre mort, dessinée : pas de nuage par-dessus.
                if (fl.acts == null) burst(art.anim(if (foeNow().boss) "fx_boom" else "fx_death"), foeMid.toInt(), foeHeart, .55f)
            }
            RpgEvents.LOOT -> {
                // Chaque pièce vole avec son dessin, même quand plusieurs tombent à la même image (mimic, Avidité).
                val id = e.value[i].toLong()
                val item = engine.state.bag.lastOrNull { it.id == id }
                val rarity = e.flag[i] and (RpgEvents.BETTER or RpgEvents.CHEST).inv()
                // Une pièce de l'antre a déjà eu sa roulette : elle va au sac sans tomber sur la bande.
                if (item != null && (e.flag[i] and RpgEvents.CHEST) == 0) drop(art.icon(item), rarity, foeMid, foeTop + 6f)
                if (e.flag[i] and RpgEvents.BETTER != 0) hasBetter = true
                if (rarity >= MYTHIC) newMythic = true
            }
            // Une pièce démontée dès sa chute sort du monstre puis éclate en poussière ; une vieille pièce du sac plein, sa poussière seule.
            RpgEvents.SCRAP -> engine.scrapped(e.value[i].toLong()).takeIf { e.value[i] > 0.0 }
                ?.let { drop(art.icon(it), e.flag[i], foeMid, foeTop + 6f, scrap = true) }
                ?: loot(DUST_LOOT, foeMid, foeTop, 3)
            RpgEvents.STORM -> {
                // La foudre du pouvoir Tempête : un éclair dessiné en code (PxVfx.bolt, 28/11/2026, à la place du dessin
                // fx_shock) tombe du haut de la bande sur le cœur du monstre, d'un peu à côté chaque fois.
                val from = foeMid + ((time * 37f).toInt() % 17 - 8).toFloat()
                vfx.bolt(from, 0f, foeMid, foeHeart.toFloat(), PxVfx.ZAP, 1.1f)
                hit(format.short(e.value[i]), foeMid - 6f, foeTop - 24f, PxPal.CYAN, 1, .8f)
            }
            RpgEvents.SPELL -> spell(e.flag[i], e.value[i], foeMid, foeTop, hitX(), hitY())
            RpgEvents.THORNS -> hit(format.short(e.value[i]), foeMid - 10f, foeTop - 4f, PxPal.ORANGE)
            // Les autres pouvoirs : la brûlure en petits chiffres de feu, l'esquive (un zéro au-dessus du héros),
            // et ce qui entame le monstre dès son arrivée (dégâts reportés, fauchage) en violet.
            RpgEvents.POWER -> when (e.flag[i]) {
                RpgPower.BURN.ordinal -> {
                    hit(format.short(e.value[i]), foeMid + 9f, foeTop - 8f, PxPal.FLAME)
                    // Le monstre brûle : une langue de feu monte de lui à chaque brûlure, chaque fois d'un autre endroit.
                    vfx.wisp(hitX(), hitY(), PxVfx.HOT, .55f, life = .35f, speed = 2.2f)
                }
                RpgPower.DODGE.ordinal -> hit("0", heroX.toFloat(), ground - 52f, PxPal.CYAN)
                else -> hit(format.short(e.value[i]), foeMid, foeTop - 22f, PxPal.VIOLET, 1, .9f)
            }
            RpgEvents.COLLECTED -> {
                // Une collection complète : une gerbe de petites formes (ronds, triangles, carrés, losanges, étoiles) monte du héros.
                vfx.bubbles(heroX.toFloat(), ground - 22f, PxRamps.TEAL, PxVfx.MIXED, 1.1f, 12)
            }
            RpgEvents.AURA -> {
                // Le butin d'un monstre à aura : il jaillit en gerbe vers son compteur, chacun avec sa forme
                // (étoiles). La belle pièce, elle, tombe comme les autres pièces (LOOT).
                val kind = e.flag[i]
                val what = when (RpgAura.ALL[kind]) {
                    RpgAura.DUST -> DUST_LOOT; else -> -1
                }
                if (what >= 0) {
                    gain("+" + format.short(e.value[i]), foeMid, foeTop - 12f, AURA[kind * 3 + 2], 2, 1.1f)
                    loot(what, foeMid, foeHeart.toFloat(), 8, 1.1f)
                }
            }
            RpgEvents.REVIVED -> {
                levelGlow = 1f
                // Le phénix : une spirale d'or qui ondule et tourne au sol autour du héros, puis des étoiles au-dessus de lui.
                vfx.spiral(heroX.toFloat(), ground - 1f, PxVfx.GOLD, 1.4f, arms = 3, flat = .38f)
                vfx.twinkle(heroX.toFloat(), ground - 30f, PxVfx.GOLD, 1f, delay = .35f)
            }
            RpgEvents.RUNE -> {
                // Une rune : elle vole vers le sac, dessinée fin.
                fly(art.rune(RpgRules.RUNE_ART), foeMid, foeTop, w - 10f, 9f, 1.1f, fine = true)
            }
            RpgEvents.SCROLL -> {
                // Un parchemin (du mimic) : un éclat doré, et il vole vers le sac.
                vfx.twinkle(foeMid, foeTop - 6f, PxVfx.GOLD, 1.1f)
                fly(art.scroll(), foeMid, foeTop, w - 10f, 9f, 1.2f, fine = true)
            }
            RpgEvents.GLOBE -> {
                // Une boule à paysage : un éclair turquoise, des flocons, et elle vole vers le coffre de l'antre, où elle se secoue.
                vfx.twinkle(foeMid, foeTop - 6f, PxRamps.ICE, 1.1f)
                // Un seul bouton sur la bande (options) : elle vole vers le sac.
                fly(art.globe().frames[0], foeMid, foeTop, w - 10f, 1f + buttonStep() * (buttonCount() - .5f), 1.3f, fine = true)
            }
            RpgEvents.MIMIC -> when (e.flag[i]) {
                // Attrapé : une spirale violette s'ouvre là où il se montre, au fond de son caveau.
                0 -> { vfx.spiral(foeMid, foeHeart.toFloat(), PxRamps.ARCANE, 1.2f, arms = 2, turn = -1) }
                // Battu : son or jaillit vers le compteur, sa poussière aussi ; sa pièce suit.
                1 -> {
                    gain("+" + format.short(e.value[i]), foeMid, foeTop - 4f, PxPal.YELLOW, 2, 1.2f)
                    loot(GOLD_LOOT, foeMid, foeHeart.toFloat(), 12, 1.1f)
                    loot(DUST_LOOT, foeMid, foeHeart.toFloat(), 4, 1f, .3f)
                }
            }
        }
        e.clear()
    }

    // ── Dessin ────────────────────────────────────────────────────────────────────────────────

    private fun foeNow(): RpgFoe =
        if (engine.phase == RpgEngine.Phase.WALK) RpgRules.foeAt(engine.state.floor, engine.state.wave) else engine.foe

    /**
     * Le dessin du monstre ; sous la moitié de sa vie, son second dessin s'il en a un (le chevalier à l'épée
     * enchantée), qui reste jusqu'à la fin du combat.
     */
    private fun foeLook(): RpgArt.FoeLook {
        val base = engine.state.let {
            if (engine.mimic) art.mimicLook else if (it.zombie && it.critter) art.critter(foeNow(), it.floor, it.wave)
            else if (it.zombie && it.horde) art.horde(foeNow(), it.floor, it.wave)
            else if (it.zombie) art.zombie(foeNow(), it.floor, it.wave)
            // Le dessin tiré par le moteur parmi les découvertes (27/11/2026).
            else engine.comingLook().let { l -> if (l >= 0) art.foeLook(RpgFinds.beastOf(l), RpgFinds.drawingOf(l), it.floor, dress, engine.foePick)
                else art.foe(HOME, foeNow(), it.floor, dress, pick = engine.foePick) }
        }
        introFrom = metAt
        if (!base.hasSecond || engine.mimic || engine.phase == RpgEngine.Phase.WALK || engine.foeHp > engine.foeMaxHp * .5) {
            shiftAt = -1f
            return base
        }
        if (shiftAt < 0f) shiftAt = time
        introFrom = shiftAt
        return base.second ?: base
    }

    /** Où en est le coffre qui traverse la bande, de droite à gauche : le milieu de ses pieds. */
    private fun chestX(): Int = (w + 20 - engine.chest * (w + 40)).roundToInt()

    /** Pose [sp] centré en ([cx], [cy]), chaque pixel en carré de [z] × [z] (1 : tel quel). */
    private fun zoomed(on: PxScreen, sp: PxSprite, cx: Float, cy: Float, z: Int) {
        if (z <= 1) { on.blitC(sp, cx, cy); return }
        val x0 = (cx - sp.w * z / 2f).roundToInt(); val y0 = (cy - sp.h * z / 2f).roundToInt()
        for (y in 0 until sp.h) for (x in 0 until sp.w) {
            val c = sp.px[y * sp.w + x]
            if (c != 0) on.rect(x0 + x * z, y0 + y * z, z, z, c)
        }
    }

    /** Où passe la jonction du décor qui arrive, en pixels de la bande depuis le bord gauche : de w + [SEAM] à -[SEAM], en [SEAM_TIME] s. */
    private fun seamCut(): Float = w + SEAM - (time - seamFrom) / SEAM_TIME * (w + 2 * SEAM)

    /** Une couche de [cw] × [ch] : [old] si elle a la bonne largeur et assez de lignes, sinon une neuve à sa juste taille. */
    private fun layer(old: PxScreen?, cw: Int, ch: Int): PxScreen =
        (old?.takeIf { it.w == cw && it.maxH >= ch } ?: PxScreen(cw, ch, ch).also { if (old != null) usedRows.remove(old) }).also { it.resize(ch) }

    /**
     * Le décor à passer à [RpgBackdrop.draw] : null pour celui d'un monde (la Prairie, ou le décor de base d'un autre
     * monde gagné dans une boule), qui se peint alors avec sa météo ; [homeOf] donne ce monde.
     */
    private fun special(look: RpgArt.WorldLook): RpgArt.WorldLook? = if (RpgArt.WORLDS.any { it === look }) null else look

    /** Le monde à passer à [RpgBackdrop.draw] avec [look] : le sien si c'est le décor d'un monde, sinon la Prairie. */
    private fun homeOf(look: RpgArt.WorldLook): Int = RpgArt.WORLDS.indexOfFirst { it === look }.let { if (it < 0) HOME else it }

    /**
     * Le décor : celui de base (la Prairie), ou un décor gagné (choisi, ou à son tour). Quand il change (un autre décor
     * à son tour ou choisi), le nouveau arrive par la droite et l'ancien s'en va à gauche. La jonction balaie la bande
     * d'elle-même en [SEAM_TIME] seconde, sans suivre le défilement (29/11/2026, sa demande : avant, elle allait au pas
     * du chemin et attendait au bord pendant les combats). Elle est tramée sur [SEAM] pixels de chaque côté ([RpgSeam]).
     */
    private fun worldScenery(s: PxScreen) {
        val st = engine.state
        val target = art.skinLook(st) ?: RpgArt.WORLDS[HOME]
        if (shownLook == null) shownLook = target
        if (target === shownLook) comingLook = null
        else if (target !== comingLook) {
            if (comingLook == null) seamFrom = time
            comingLook = target
        }
        // La jonction est sortie à gauche : le nouveau décor est le décor montré, son dessinateur garde ses tirages.
        if (comingLook != null && seamCut() + SEAM <= 0f) {
            shownLook = comingLook; comingLook = null
            val t = scenery; scenery = incoming; incoming = t
        }
        val old = shownLook!!
        val new = comingLook
        scenery.portal = if (st.zombie) -1f else engine.portal
        scenery.portalKind = engine.portalKind
        incoming.portal = -1f
        // Le défilement quand le portail en cours est entré : gardé ici, il survit au changement de décor.
        if (scenery.portal < 0f) portalFrom = Float.NaN else if (portalFrom.isNaN()) portalFrom = scroll
        scenery.portalFrom = portalFrom
        // Les couches du décor gardées d'une image à l'autre : pas pendant le passage à un autre décor.
        scenery.cached = new == null
        incoming.cached = false
        carry(scenery)
        scenery.draw(s, homeOf(old), w, h, ground, scroll, time, st.kills, special(old))
        // Sorti à gauche : il s'en va (et repassera s'il n'a pas été touché).
        if (scenery.portalOut) engine.portalLeft()
        gather(scenery)
        castNow = scenery.cast
        deckShown = scenery.deck.takeIf { it.count > 0 }
        if (new == null) return
        val m = layer(mix, w, h).also { mix = it }
        carry(incoming)
        incoming.draw(m, homeOf(new), w, h, ground, scroll, time, st.kills, special(new))
        gather(incoming)
        val cut = seamCut().toInt()
        // Chacun prend la lumière du décor où il se tient : de part et d'autre de la jonction, tramée comme elle.
        castAfter = incoming.cast; castFrom = cut - SEAM; castSpan = SEAM * 2
        RpgSeam.join(s, m, cut, SEAM)
        // Leurs couches sous la bande se partagent l'écran à la jonction.
        deckComing = incoming.deck.takeIf { it.count > 0 }
        deckCut = cut
    }

    /** Où en est l'animation que [mimicPose] vient de choisir, de 0 à 1 ; négatif : elle tourne en boucle. */
    private var poseAt = -1f
    /** Depuis combien de temps le coup du monstre est parti, en secondes ; négatif : il ne frappe pas. */
    private var foeAge = -1f
    /** La couche fine du monstre, quand c'est le héros qui frappe : il y perce sa place, son coup passe devant. */
    private var overFoe: PxScreen? = null

    /** Le mimic au combat : il se montre, mord le héros, tombe ou se referme. */
    private fun mimicPose(phase: RpgEngine.Phase): PxAnim {
        val t = engine.phaseTime
        poseAt = -1f
        return when {
            phase == RpgEngine.Phase.WIN -> { poseAt = t / RpgEngine.MIMIC_OUT; art.mimic(if (engine.foeHp <= 0.0) "death" else "hide") }
            phase == RpgEngine.Phase.FIGHT && t < RpgEngine.MIMIC_INTRO -> { poseAt = t / RpgEngine.MIMIC_INTRO; art.mimic("reveal") }
            // Le coup part avant l'impact : la morsure ou la langue commence BITE_LEAD secondes plus tôt, pour toucher à l'instant du dégât.
            phase == RpgEngine.Phase.FIGHT && engine.foeCooldown <= BITE_LEAD -> {
                poseAt = (BITE_LEAD - engine.foeCooldown) / BITE_TIME
                foeAge = BITE_LEAD - engine.foeCooldown
                art.mimic("bite")
            }
            phase == RpgEngine.Phase.FIGHT && engine.sinceFoeStrike < BITE_TIME - BITE_LEAD -> {
                poseAt = (BITE_LEAD + engine.sinceFoeStrike) / BITE_TIME
                foeAge = BITE_LEAD + engine.sinceFoeStrike
                art.mimic("bite")
            }
            else -> art.mimic("idle")
        }
    }

    /**
     * Un zombie : il arrive en marchant (en courant d'abord, pour qui court), attend au repos, lance son coup assez tôt
     * pour qu'il porte à l'instant où le moteur frappe, et joue sa mort en entier. Comme [mimicPose], [poseAt] dit où
     * en est une animation jouée une fois, et [poseFps] la cadence d'une animation en boucle.
     */
    private fun undeadPose(fl: RpgArt.FoeLook, acts: RpgArt.Acts, phase: RpgEngine.Phase): PxAnim {
        poseAt = -1f; poseFps = fl.fps
        when (phase) {
            RpgEngine.Phase.WALK -> {
                // Celui qui attend autrement (le loup-garou en homme) se tient au repos sur le chemin.
                acts.wait?.let { return it }
                poseFps = acts.walkFps
                val run = acts.run
                return if (run != null && engine.phaseTime < engine.walkTime() * WALK_CRUISE) { poseFps = RUN_FPS; run } else acts.walk
            }
            RpgEngine.Phase.WIN -> {
                poseAt = engine.phaseTime / engine.winTime()
                return acts.deaths[(engine.state.kills % acts.deaths.size).toInt()]
            }
            else -> {
                // Son entrée en scène, jouée une fois : la transformation du loup-garou, l'épée du chevalier qui s'enchante.
                val intro = acts.intro
                if (intro != null && (phase == RpgEngine.Phase.FIGHT || phase == RpgEngine.Phase.DOWN)) {
                    val span = intro.frames.size * INTRO_FRAME
                    val t = time - introFrom
                    if (t >= 0f && t < span) { poseAt = t / span; return intro }
                }
                // Ses coups alternent leurs dessins, un coup sur deux : le prochain, et celui qui vient de porter ([foeHits]).
                val next = (foeHits + 1) % acts.attacks.size
                val last = foeHits % acts.attacks.size
                // Un coup de quelques images ne s'étire pas : un dixième de seconde par image, au plus.
                val span = minOf(ATTACK_TIME, engine.foe.interval * .8f, acts.attacks[next].frames.size * .1f)
                val lead = span * acts.hits[next]
                if (phase == RpgEngine.Phase.FIGHT && engine.foeCooldown <= lead) {
                    poseAt = (lead - engine.foeCooldown) / span
                    foeAge = lead - engine.foeCooldown
                    return acts.attacks[next]
                }
                if (engine.sinceFoeStrike < span * (1f - acts.hits[last])) {
                    poseAt = acts.hits[last] + engine.sinceFoeStrike / span
                    foeAge = span * acts.hits[last] + engine.sinceFoeStrike
                    return acts.attacks[last]
                }
                // Un coup critique la fait plier, quand elle ne frappe pas.
                val hurt = acts.hurt
                if (hurt != null && foeHurt < HURT_TIME) {
                    poseAt = foeHurt / HURT_TIME
                    return hurt
                }
                // De temps en temps, son second repos.
                val other = acts.idle2
                return if (other != null && (time / IDLE_TURN).toInt() % 3 == 2) other else fl.anim
            }
        }
    }

    private var poseFps = 0f

    /** Le bord gauche du monstre au combat. */
    private fun fightX(): Int = heroX + 24

    /** Le chemin d'une marche : du bord droit (monstre hors de la bande) jusqu'au contact. */
    private fun walkTotal(): Float = (w - fightX() + 12).toFloat()

    /** La part du chemin faite au temps [k] (0 à 1 de la marche) : vitesse constante, puis arrêt en douceur. */
    private fun walkShare(k: Float): Float {
        val a = WALK_CRUISE
        val whole = (1f + a) / 2f
        return if (k <= a) k / whole else (a + (k - a) - (k - a) * (k - a) / (2f * (1f - a))) / whole
    }

    /**
     * Les lumières du premier plan de l'image, en pixels de la bande : pour chacune x, y, rayon, couleur. L'aura du
     * monstre, les coups, les sorts et les éclairs : elles éclairent le chemin et ce qui défile avec lui
     * ([RpgBackdrop.lamp]), et tous ceux qui s'y tiennent, sur chaque couche ([carry]) ; jamais le lointain.
     */
    private val carried = IntArray(CARRIED * 4)
    private var carriedCount = 0
    /**
     * Ce que reçoivent les personnages : les lumières du premier plan, puis celles du décor qui les atteignent (un feu
     * au bord du chemin, une torche) avec leur écart de plan ([RpgBackdrop.reach]) : x, y, rayon, couleur, écart.
     */
    private val lit = IntArray(PxScreen.LAMPS * 5)
    private var litCount = 0

    private fun carriedLights() {
        carriedCount = 0
        val flicker = (time * 6f).toInt() and 1
        // La lanterne de la villageoise, allumée : sa flamme, un peu devant elle.
        if (ladyLit()) RpgPals.index("lady").let { i ->
            carriedLight(palX[i] + LADY_LAMP_X, palFoot[i] - LADY_LAMP_UP, LADY_LIGHT + flicker, PxLight.LANTERN)
        }
        // Le soin : une lueur verte autour de celle qui soigne.
        if (healGlow > 0f) carriedLight(palX[healer], palFoot[healer] - 14, (HEAL_LIGHT * healGlow / HEAL_GLOW).toInt(), HEAL_COLOR)
        val phase = engine.phase
        // Un monstre à aura luit de sa couleur, autour de lui.
        val aura = engine.aura
        if (aura != 0 && phase != RpgEngine.Phase.WIN) {
            val fl = foeLook()
            val cx = (foeLeft() + fl.restW / 2f).roundToInt(); val cy = ground + 1 - fl.lift - fl.restH / 2
            carriedLight(cx, cy, maxOf(fl.restW, fl.restH) / 2 + AURA_LIGHT + flicker * 2, vivid(RpgArt.AURA[aura * 3 + 1]))
        }
        // Le phénix qui relève le héros : une lueur dorée sur lui.
        if (levelGlow > 0f) carriedLight(heroX, ground - 20, (LEVEL_LIGHT * levelGlow).toInt(), LEVEL_COLOR)
        // Les effets qui brillent : coups d'épée, impacts, éclairs, explosions, du plus récent au plus ancien.
        for (b in bursts) {
            val a = b.anim ?: continue
            if (b.t >= b.span) continue
            val k = b.t / b.span
            val sp = a.once(k)
            val c = brightOf(sp)
            if (c == 0) continue
            val r = ((maxOf(sp.w, sp.h) * .7f + BURST_LIGHT) * (1f - k * .6f)).toInt()
            carriedLight(b.x, if (b.foot) b.y - sp.h / 2 else b.y, r, c)
        }
        for (k in 0 until vfx.capacity) if (vfx.light(k, vfxLight)) carriedLight(vfxLight[0], vfxLight[1], vfxLight[2], vfxLight[3])
        for (k in 0 until tapVfx.capacity) if (tapVfx.light(k, vfxLight)) carriedLight(vfxLight[0], vfxLight[1], vfxLight[2], vfxLight[3])
        // Les sorts et les éclats qui volent (pas le butin ni le minerai, qui tombent).
        for (f in fx) {
            val sp = f.sprite ?: continue
            if (f.life <= 0f || f.fine || f.gravity != 0f) continue
            val c = brightOf(sp)
            if (c != 0) carriedLight(f.x.roundToInt(), f.y.roundToInt(), SHOT_LIGHT, c)
        }
        // Les personnages reçoivent tout cela au premier plan ; le décor y ajoutera ses feux ([gather]).
        litCount = 0
        for (n in 0 until carriedCount) {
            val i = n * 4; val o = litCount++ * 5
            lit[o] = carried[i]; lit[o + 1] = carried[i + 1]; lit[o + 2] = carried[i + 2]; lit[o + 3] = carried[i + 3]; lit[o + 4] = 0
        }
    }

    private fun carriedLight(x: Int, y: Int, radius: Int, color: Int) {
        if (carriedCount == CARRIED || radius <= 0) return
        val i = carriedCount++ * 4
        carried[i] = x; carried[i + 1] = y; carried[i + 2] = radius; carried[i + 3] = color
    }

    /** Le bord gauche du monstre à cette image, sans les petits sursauts des coups : pour la lumière de son aura. */
    private fun foeLeft(): Float {
        if (engine.phase != RpgEngine.Phase.WALK) return fightX().toFloat()
        val k = (engine.phaseTime / engine.walkTime()).coerceIn(0f, 1f)
        return fightX() + walkTotal() * (1f - walkShare(k))
    }

    /** La couleur [c] poussée à sa pleine clarté (son canal le plus fort à 255) : une lumière de cette teinte. */
    private fun vivid(c: Int): Int {
        val r = c shr 16 and 255; val g = c shr 8 and 255; val b = c and 255
        val m = maxOf(1, r, g, b)
        return (r * 255 / m shl 16) or (g * 255 / m shl 8) or (b * 255 / m)
    }

    /**
     * La lumière d'un dessin d'effet : la teinte de ses pixels les plus clairs, poussée à sa pleine clarté ; 0 s'il ne
     * brille pas (un nuage de fumée, une flèche). Retenue pour chaque image.
     */
    private val brights = java.util.IdentityHashMap<PxSprite, Int>()

    private fun brightOf(sp: PxSprite): Int {
        brights[sp]?.let { return it }
        var r = 0L; var g = 0L; var b = 0L; var n = 0
        for (c in sp.px) {
            if (c == 0) continue
            val cr = c shr 16 and 255; val cg = c shr 8 and 255; val cb = c and 255
            if (maxOf(cr, cg, cb) >= 210) { r += cr; g += cg; b += cb; n++ }
        }
        val out = if (n < BRIGHT_MIN) 0 else vivid(((r / n).toInt() shl 16) or ((g / n).toInt() shl 8) or (b / n).toInt())
        if (brights.size > 512) brights.clear()
        brights[sp] = out
        return out
    }

    /** Annonce les lumières du premier plan au décor [b], juste avant qu'il se peigne. */
    private fun carry(b: RpgBackdrop) {
        for (n in 0 until carriedCount) b.lamp(carried[n * 4], carried[n * 4 + 1], carried[n * 4 + 2], carried[n * 4 + 3])
    }

    /** Ajoute aux lumières des personnages celles du décor [b], qui vient de se peindre, qui les atteignent. */
    private fun gather(b: RpgBackdrop) {
        for (n in 0 until b.reachCount) {
            if ((litCount + 1) * 5 > lit.size) return
            System.arraycopy(b.reach, n * 5, lit, litCount++ * 5, 5)
        }
    }

    /**
     * Donne à la couche [on] la lumière des personnages ([castNow], et celle du décor qui arrive) et toutes leurs
     * lumières, à son échelle : [k] pixels de la couche par pixel de la bande (la couche fine des zombies et des grands
     * monstres).
     */
    private fun carry(on: PxScreen, k: Int = 1) {
        if (unlit()) { douse(on); return }
        on.light = castNow
        on.lightAfter = castAfter; on.lightFrom = castFrom * k; on.lightSpan = castSpan * k
        val dark = castNow != 0 || castSpan > 0 && castAfter != 0
        on.lightMap = null
        on.clearLamps()
        if (dark) for (n in 0 until litCount) {
            val i = n * 5
            on.lamp(lit[i] * k, lit[i + 1] * k, lit[i + 2] * k, lit[i + 3], lit[i + 4] * k)
        }
    }

    /** [carry] pour une couche dont la finesse n'est pas un nombre entier (celle de Shaia). */
    private fun carry(on: PxScreen, k: Float) {
        if (unlit()) { douse(on); return }
        on.light = castNow
        on.lightAfter = castAfter; on.lightFrom = (castFrom * k).roundToInt(); on.lightSpan = (castSpan * k).roundToInt()
        val dark = castNow != 0 || castSpan > 0 && castAfter != 0
        on.lightMap = null
        on.clearLamps()
        if (dark) for (n in 0 until litCount) {
            val i = n * 5
            on.lamp((lit[i] * k).roundToInt(), (lit[i + 1] * k).roundToInt(), (lit[i + 2] * k).roundToInt(), lit[i + 3], (lit[i + 4] * k).roundToInt())
        }
    }

    /** Le feu follet est là (même caché) : le héros, les compagnons et les monstres ne s'assombrissent jamais ; le décor si. */
    private fun unlit(): Boolean = RpgPals.has(engine.state, RpgPalPerk.LIGHT)

    /** Rend à la couche [on] ses couleurs telles quelles : plus de pénombre ni de lumières. */
    private fun douse(on: PxScreen) {
        on.light = 0; on.lightSpan = 0; on.lightMap = null; on.clearLamps()
    }

    private fun draw() {
        val s = screen
        val zombie = engine.state.zombie
        carriedLights()
        deckShown = null; deckComing = null
        castNow = 0; castAfter = 0; castSpan = 0
        val vault = if (engine.mimic) art.vaultLook() else null
        if (engine.mimic && vault == null) RpgVault.draw(s, w, h, ground, time)
        else if (vault != null || zombie) {
            // Le caveau du mimic et le cimetière des zombies se montrent d'un coup. Le caveau ne défile pas : il est calé
            // sur le bord droit de la bande.
            // La forêt mystérieuse des critters, le camp de la horde ; sans fichiers de décors (bancs d'essai) : le cimetière.
            val look = vault ?: (if (engine.state.critter) art.critterLook() else if (engine.state.horde) art.hordeLook() else null) ?: RpgArt.GRAVEYARD
            val shift = if (vault != null) (RpgSkins.VAULT_W - w).toFloat() else scroll
            carry(aside)
            aside.cached = true
            aside.draw(s, HOME, w, h, ground, shift, time, engine.state.kills, look)
            gather(aside)
            castNow = aside.cast
            deckShown = aside.deck.takeIf { it.count > 0 }
        } else worldScenery(s)
        // La nuit et dans un décor sombre, les personnages s'assombrissent avec lui ; en plein jour, rien ne change.
        // Près d'une lanterne, ils reprennent leurs couleurs, par paliers, comme le sol autour d'eux.
        val phase = engine.phase
        // Le monstre.
        val fl = foeLook()
        val anim = fl.anim
        val acts = if (engine.mimic) null else fl.acts
        // Un monstre dessiné plus fin que la bande a sa couche ; ce qui passe devant lui va alors sur une troisième.
        // Une pierre runique qui vole se pose aussi sur la couche fine.
        val fineFoe = fl.fine > 1
        var fineFx = false
        for (f in fx) if (f.life > 0f && f.fine) fineFx = true
        // Une belle pièce présentée au milieu de la bande : son médaillon et ses rayons ont leur couche, devant tout.
        overed = drops.any { it.sprite != null && it.hold > 0f && it.t >= SHOW_POP && it.t < SHOW_POP + it.hold }
        if (overed) layer(over, w * OVER_FINE, h * OVER_FINE).also { over = it }.let(::wipe)
        // Un héros dessiné plus fin que la bande (Shaia) a la sienne.
        val fineHero = look.grain > 1f
        heroFined = fineHero
        if (fineHero) {
            val k = look.grain
            layer(heroFine, (w * k).roundToInt(), (h * k).roundToInt()).also { heroFine = it }.let(::wipe)
        }
        heroBelow = false
        // Un nouveau coup du monstre : on les compte pour alterner parade et coup encaissé.
        if (engine.sinceFoeStrike < lastFoeStrike) foeHits++
        lastFoeStrike = engine.sinceFoeStrike
        // Les compagnons plus petits que leur dessin ont la couche de l'équipe.
        val st0 = engine.state
        crewed = st0.pals.any { RpgArt.TEAM_FINE > art.palFine(wornSkin(it)) }
        // L'équipe, le héros et le chat ne sont plus peints sur la bande : ce sont des figures, posées par la carte
        // graphique dans leur ordre ([figures]) ; ce qui vient après eux (coups, butin, chiffres) va sur la couche du dessus.
        figureCount = 0; figureLayers = 0
        foeLater = null
        // Un monstre fin sans aura est une figure ([foeFigure]) ; avec son aura (des effets autour de lui), il garde sa couche.
        val foeFig = fineFoe && engine.aura == 0
        layered = true
        var o = s
        if (layered) {
            val k = if (fineFoe) fl.fine else RpgArt.ZOMBIE_FINE
            // Une couche fine gardée par finesse : un boss quatre fois plus fin ne fait pas refaire celle des zombies.
            // Seulement s'il y a quelque chose de fin à y poser (un monstre, une pierre qui vole).
            if (fineFoe && !foeFig || fineFx) {
                val f = layer(fines.getOrNull(k), w * k, h * k).also { if (k < fines.size) fines[k] = it; fine = it }
                wipe(f)
            } else fine = null
            val t = layer(top, w, h).also { top = it }
            wipe(t)
            o = t
        }
        // Son dessin commence à la place de combat, sans le vide que laisse parfois sa marge.
        var left = fightX().toFloat() - fl.pad
        var visible = true
        when (phase) {
            RpgEngine.Phase.WALK -> {
                val k = (engine.phaseTime / engine.walkTime()).coerceIn(0f, 1f)
                left += walkTotal() * (1f - walkShare(k))
            }
            RpgEngine.Phase.FIGHT, RpgEngine.Phase.DOWN -> {
                // Un zombie a son propre coup, dessiné : pas de bond en plus.
                if (engine.sinceFoeStrike < .12f && acts == null) left -= 4f
                // Les coups d'épée du héros le font reculer (il garde ses couleurs : l'effet du coup suffit).
                if (engine.sinceStrike < .07f) left += 2f
            }
            // Vaincu : il reste un instant, puis le nuage de l'effet prend sa place. Un zombie joue sa mort ;
            // ce qu'il en reste à terre clignote avant de disparaître.
            RpgEngine.Phase.WIN -> if (engine.mimic) {} else if (acts != null) {
                if (engine.winTime() > .6f && engine.phaseTime > engine.winTime() - .2f && (time * 30f).toInt() and 1 == 0) visible = false
            } else if (engine.phaseTime >= RpgEngine.WIN_TIME * .3f) visible = false
        }
        // Un monstre qui vole ondule.
        val flying = fl.lift >= FLY
        val foot = ground + 1 - fl.lift - if (flying) (sin(time * 5f) * 2f).roundToInt() else 0
        // Celui qui frappe passe devant l'autre, pour que son coup se voie (s'ils frappent ensemble : le dernier parti).
        // Un monstre de la bande se dessine alors après le héros ; sur sa couche fine (au-dessus de lui), c'est le héros
        // qui y perce sa place.
        val heroAge = heroSwing(phase)
        var foeLate: PxAnim? = null
        var lateSp: PxSprite? = null
        var pierceFoe: PxScreen? = null
        if (visible) {
            val x = left.roundToInt()
            // Le mimic change d'allure selon ce qu'il fait ; les autres n'ont que la leur.
            // Un zombie aussi : marche, repos, coup, mort.
            foeAge = -1f
            val pose = if (engine.mimic) mimicPose(phase) else if (acts != null) undeadPose(fl, acts, phase) else anim
            val sp = if ((engine.mimic || acts != null) && poseAt >= 0f) pose.once(poseAt)
                else pose.at(time, if (acts != null) poseFps else fl.fps)
            // Celui qui n'a pas de coup dessiné bondit : c'est son coup.
            if (acts == null && !engine.mimic && phase == RpgEngine.Phase.FIGHT && engine.sinceFoeStrike < .12f) foeAge = engine.sinceFoeStrike
            val foeFront = foeAge >= 0f && (heroAge < 0f || foeAge < heroAge)
            if (heroAge >= 0f && !foeFront && fineFoe && !foeFig) pierceFoe = fine
            // Un monstre fin se pose sur sa couche, les autres sur la bande. Un monstre à aura garde ses couleurs : un
            // effet par butin l'entoure (RpgAuraFx), une moitié derrière lui, l'autre devant.
            val k = if (fineFoe) fl.fine else 1
            // Le monstre en figure n'a pas de couche : la bande ne sert alors qu'à ce qui n'y est pas posé.
            val on = if (fineFoe && !foeFig) fine!! else s
            val cx = (x + fl.restW / 2) * k
            val kind = engine.aura
            if (kind != 0) RpgAuraFx.draw(on, kind, cx.toFloat(), (foot * k).toFloat(), fl.restW, fl.restH, k, time, front = false)
            if (foeFront && !fineFoe) { foeLate = pose; lateSp = sp }
            else if (foeFig) {
                // Une figure : sous l'équipe et le héros quand le héros frappe (son coup passe devant), sinon par-dessus eux.
                if (heroAge >= 0f && !foeFront) foeFigure(pose, sp, cx, foot, k)
                else { foeLater = pose; foeLaterSp = sp; foeLaterX = cx; foeLaterFoot = foot; foeLaterK = k }
            }
            else foeBody(on, pose, sp, cx, foot, k, kind, fl)
            // Sa vie : sous ses pieds, sur le chemin, à la même hauteur que celle du héros.
            if (phase == RpgEngine.Phase.FIGHT || phase == RpgEngine.Phase.DOWN)
                bar(s, x + 1, ground + BAR, fl.restW - 2, (engine.foeHp / engine.foeMaxHp).toFloat(), PxPal.RED)
            // Une découverte qui paraît pour la première fois : « Nouveau ! » au-dessus de sa tête, qui flotte un peu.
            if (engine.isNewFoe()) newTag()?.let { tag ->
                val top = maxOf(foot - fl.restH - 7f + sin(time * 4f) * 1.5f, HUD + 8f)
                hud.center(tag, ((x + fl.restW / 2f) * hud.px).roundToInt(), (top * hud.px).roundToInt(), textK())
            }
            // Le temps qu'il reste pour en finir : un filet sous sa vie, toujours face à un boss, sinon seulement
            // quand le combat traîne. Il clignote en rouge sur la fin.
            val clock = engine.fightLeft()
            if (phase == RpgEngine.Phase.FIGHT && (engine.foe.boss || engine.mimic || clock < .5f)) {
                val late = clock < .25f
                under(s, x + 1, fl.restW - 2, if (!late || (time * 8f).toInt() and 1 == 0) clock else 0f, if (late) PxPal.RED else PxPal.YELLOW)
            }
        }
        // Le héros prend la lumière du décor ; sa barre et ses repères, dessinés sans dessin du pack, non.
        carry(s)
        // Ceux que le joueur a posés par-dessus le héros se dessinent après lui.
        lineUp()
        team(s, phase, 0, front)
        overFoe = pierceFoe
        hero(s, phase)
        overFoe = null
        team(s, phase, front, drawn.size)
        douse(s)
        foeLater?.let { a -> foeLaterSp?.let { foeFigure(a, it, foeLaterX, foeLaterFoot, foeLaterK) } }
        // Le monstre de la bande qui frappe : par-dessus le héros, jusque sur sa couche fine.
        val late = foeLate; val lateS = lateSp
        if (late != null && lateS != null) {
            val cx = left.roundToInt() + fl.restW / 2
            // Par-dessus le héros et l'équipe, qui sont des figures : lui aussi, sur une couche à lui, juste après eux.
            val f = figureLayer()
            covering(s) { foeBody(f, late, lateS, cx, foot, 1, engine.aura, fl) }
            endLayer(f)
        }
        // Effets : animations jouées une fois, nombres qui sautent, butin qui vole vers le sac.
        for (f in bursts) {
            val a = f.anim ?: continue
            if (f.t >= f.span) continue
            val sp = a.once(f.t / f.span)
            if (f.foot) a.put(o, sp, f.x, f.y) else o.blit(sp, f.x - sp.w / 2, f.y - sp.h / 2)
        }
        vfx.draw(o)
        tapVfx.draw(o)
        hud.clear()
        for (d in drops) drawDrop(d)
        for (f in fx) if (f.life > 0f) {
            val sp = f.sprite
            // Les dessins fins sont faits pour la couche des zombies : sur celle d'un boss plus fin encore, ils gardent leur taille.
            if (sp != null && f.fine) fine?.let { zoomed(it, sp, f.x * it.w / w, f.y * it.w / w, it.w / w / RpgArt.ZOMBIE_FINE) }
            else if (sp != null) o.blitC(sp, f.x, f.y)
            else number(f)
        }
        hudLayer(o)
        // Le coffre qui passe au bas de la bande : sur la couche du dessus, par-dessus tout (monstres fins, effets,
        // boutons), pour qu'on le voie et qu'on le touche. Il prend la lumière du héros.
        if (engine.chest >= 0f) art.mimic("walk").let { carry(o); it.put(o, it.at(time, 10f), chestX(), h - 1); douse(o) }
        report?.let { hud.clear(); summary(o, it) }
        // Les lignes où chaque couche a reçu quelque chose : seules elles seront envoyées, puis effacées.
        if (overed) over?.let(::markRows)
        if (heroFined) heroFine?.let(::markRows)
        if (layered) { fine?.let(::markRows); top?.let(::markRows) }
    }

    /**
     * Les lignes de chaque couche par-dessus la bande (équipe, héros fin, monstre fin, dessus, médaillon) qui ont reçu
     * quelque chose à l'image d'avant : de la première (32 bits du haut) à la dernière exclue (32 bits du bas). Ces
     * couches sont presque vides (le ciel n'y a rien) : on n'efface et on n'envoie que ces lignes-là.
     */
    private val usedRows = java.util.IdentityHashMap<PxScreen, Long>()

    /** Les lignes de [c] à envoyer : de [rowsFrom] à [rowsTo] exclue ; toute la couche si on ne les connaît pas. */
    fun rowsFrom(c: PxScreen): Int = usedRows[c]?.let { (it ushr 32).toInt() } ?: 0
    fun rowsTo(c: PxScreen): Int = usedRows[c]?.let { minOf(c.h, it.toInt()) } ?: c.h

    /** Efface [c] sur les lignes qu'elle avait reçues ; partout si on ne les connaît pas. */
    private fun wipe(c: PxScreen) {
        val r = usedRows[c] ?: return c.clear(0)
        val a = (r ushr 32).toInt(); val b = minOf(r.toInt(), c.maxH)
        if (b > a) java.util.Arrays.fill(c.buf, a * c.w, b * c.w, 0)
    }

    /** Note les lignes de [c] qui ont reçu un pixel : des bords vers le milieu, on s'arrête au premier trouvé. */
    private fun markRows(c: PxScreen) {
        val buf = c.buf; val cw = c.w
        var a = 0
        while (a < c.h && !rowUsed(buf, a * cw, cw)) a++
        var b = c.h
        while (b > a && !rowUsed(buf, (b - 1) * cw, cw)) b--
        usedRows[c] = (a.toLong() shl 32) or b.toLong()
    }

    private fun rowUsed(buf: IntArray, from: Int, n: Int): Boolean {
        // Huit pixels à la fois : un seul test pour eux tous (la ligne vide, la plus fréquente, coûte moins cher).
        var i = from; val end = from + n; val last = end - 8
        while (i <= last) {
            if ((buf[i] or buf[i + 1] or buf[i + 2] or buf[i + 3] or buf[i + 4] or buf[i + 5] or buf[i + 6] or buf[i + 7]) != 0) return true
            i += 8
        }
        while (i < end) { if (buf[i] != 0) return true; i++ }
        return false
    }

    /**
     * Un chiffre de [fx] sur la couche de l'interface, à la finesse de l'écran : il jaillit en grossissant, se pose à
     * sa taille (un nombre entier de pixels de l'écran par point, net), puis rapetisse en s'effaçant. Un grand chiffre
     * tremble un instant en sortant.
     */
    private fun number(f: Fx) {
        val p = hud.px.toFloat()
        val age = f.span - f.life
        val t = age / f.span
        val rest = maxOf(1, Math.round(p * if (f.big) NUM_BIG else NUM_SIZE)).toFloat()
        val pop = when {
            age < NUM_POP -> .5f + .8f * (age / NUM_POP)
            age < NUM_POP * 2.5f -> 1.3f - .3f * ((age - NUM_POP) / (NUM_POP * 1.5f))
            t > .72f -> 1f - .6f * ((t - .72f) / .28f)
            else -> 1f
        }
        val shake = if (f.big && age < .25f) sin(age * 80f) * 1.3f * (1f - age / .25f) else 0f
        hud.center(numberSprite(f.text, f.color, f.ramp), ((f.x + shake) * p).roundToInt(), (f.y * p).roundToInt(), rest * pop)
    }

    /** Le monstre lui-même, sur [on] ([k] fois plus fin que la bande), et le devant de son aura. */
    private fun foeBody(on: PxScreen, pose: PxAnim, sp: PxSprite, cx: Int, foot: Int, k: Int, kind: Int, fl: RpgArt.FoeLook) {
        carry(on, k)
        pose.put(on, sp, cx, foot * k)
        douse(on)
        if (kind != 0) RpgAuraFx.draw(on, kind, cx.toFloat(), (foot * k).toFloat(), fl.restW, fl.restH, k, time, front = true)
    }

    /**
     * Depuis combien de temps le héros a lancé le coup qu'on voit, en secondes ; négatif : il ne frappe pas. Les mêmes
     * conditions que dans [fighter], sans rien compter.
     */
    private fun heroSwing(phase: RpgEngine.Phase): Float {
        if (phase != RpgEngine.Phase.FIGHT) return -1f
        val act = actAnim
        val strike = engine.sinceStrike
        return when {
            act != null && time - actStart < actSpan(act) -> time - actStart
            !look.paced && strike < slashSpan(slashFor(strikes + if (strike < lastStrike) 1 else 0)) -> strike
            else -> -1f
        }
    }

    /**
     * Efface de la couche [c] les pixels opaques de [sp], posé en ([left], [top]) sur une couche [from] fois plus fine
     * que la bande [s] ; chaque pixel couvre ce qu'il faut de [c], quelle que soit sa finesse.
     */
    private fun pierceSprite(c: PxScreen, s: PxScreen, sp: PxSprite, left: Int, top: Int, from: Float) {
        val r = c.w.toFloat() / s.w / from
        for (yy in 0 until sp.h) {
            val y0 = maxOf(0, ((top + yy) * r).toInt()); val y1 = minOf(c.h, kotlin.math.ceil((top + yy + 1) * r).toInt())
            if (y0 >= y1) continue
            for (xx in 0 until sp.w) {
                if (sp.px[yy * sp.w + xx] ushr 24 == 0) continue
                val x0 = maxOf(0, ((left + xx) * r).toInt()); val x1 = minOf(c.w, kotlin.math.ceil((left + xx + 1) * r).toInt())
                if (x0 >= x1) continue
                for (y in y0 until y1) java.util.Arrays.fill(c.buf, y * c.w + x0, y * c.w + x1, 0)
            }
        }
    }

    /** Vrai dès qu'un héros est posé sur [heroFine] dans cette image : ce qui se dessine après lui sur la bande la perce. */
    private var heroBelow = false
    private var snap = IntArray(0)

    /**
     * Dessine [draw] sur la bande [s] ; si le héros se tient déjà sur sa couche fine ([heroFine]), les pixels que
     * [draw] a changés y sont percés : ce qui vient après passe devant lui, comme sur la bande.
     */
    private inline fun covering(s: PxScreen, draw: () -> Unit) {
        val f = if (heroFined && heroBelow) heroFine else null
        // Un héros qui frappe un monstre fin perce aussi sa couche ([overFoe]).
        val m = overFoe
        if (f == null && m == null) { draw(); return }
        val n = s.w * s.h
        if (snap.size < n) snap = IntArray(n)
        System.arraycopy(s.buf, 0, snap, 0, n)
        draw()
        val buf = s.buf
        for (i in 0 until n) {
            if (buf[i] == snap[i]) continue
            if (f != null) pierce(f, s, i)
            if (m != null) pierce(m, s, i)
        }
    }

    /** Efface de la couche fine [c] le pixel [i] de la bande [s], à sa finesse. */
    private fun pierce(c: PxScreen, s: PxScreen, i: Int) {
        // Une finesse qui n'est pas un nombre entier (Shaia) : le pixel couvre de un à trois pixels de la couche.
        val k = c.w.toFloat() / s.w
        val bx = i % s.w; val by = i / s.w
        val x0 = (bx * k).toInt(); val x1 = minOf(c.w, kotlin.math.ceil((bx + 1) * k).toInt())
        val y0 = (by * k).toInt(); val y1 = minOf(c.h, kotlin.math.ceil((by + 1) * k).toInt())
        for (y in y0 until y1) java.util.Arrays.fill(c.buf, y * c.w + x0, y * c.w + x1, 0)
    }

    /** Le héros, puis sa barre de vie et son bouclier. */
    /** L'apparence que porte le compagnon [key] (choisie à la taverne, sinon la première trouvée). */
    private fun wornSkin(key: String): String =
        engine.state.palWear[key] ?: RpgPals.of(key)!!.skins.firstOrNull { it in engine.state.palSkins } ?: RpgPals.of(key)!!.skins[0]

    /** Les pieds de chaque compagnon sur la bande, dans l'ordre de [RpgPals.ALL] (pour les effets et le doigt). */
    private val palX = IntArray(RpgPals.ALL.size)
    private val palFoot = IntArray(RpgPals.ALL.size)
    /**
     * Les compagnons montrés à cette image, du dessous vers le dessus : la file d'abord, puis ceux que le joueur a posés.
     * Les [front] premiers passent derrière le héros, les autres devant ([RpgState.heroAfter]).
     */
    private val drawn = ArrayList<String>()
    private var front = 0
    /** Les dégâts des compagnons cachés pas encore montrés : ils s'ajoutent au prochain chiffre du héros. */
    private var banked = 0.0
    /** La lueur verte du soin : ce qu'il lui reste à vivre, et autour de quel compagnon (rang dans [RpgPals.ALL]). */
    private var healGlow = 0f
    private var healer = 0

    /**
     * Le chat vit sa vie dans son coin au lieu de suivre la file : le chat d'origine dans une de ses robes, avec toutes
     * ses animations ([RpgCat]) ; les autres chats avec leurs deux dessins ([RpgCatLite]).
     */
    private val cat = RpgCat(art)
    private val catLite = RpgCatLite()

    private fun catShown(): Boolean {
        val st = engine.state
        return CAT in st.pals && CAT !in st.palHidden
    }

    /** Le chat porte une robe du chat d'origine (toutes ses animations). */
    private fun fullCat(): Boolean = art.catCoat(wornSkin(CAT)) >= 0

    /** La villageoise se voit, lanterne allumée. */
    private fun ladyLit(): Boolean = engine.state.lantern && "lady" in drawn

    /** Le dessin montré : la villageoise porte sa lanterne allumée ([RpgState.lantern]). */
    private fun shownSkin(key: String): String = if (key == "lady" && engine.state.lantern) "gc_ladylit" else wornSkin(key)

    /** Sa place au sol (le coin entier pour le chat), sa hauteur (le vol compris). */
    private fun wideOf(key: String): Int = if (key == CAT && catShown()) RpgCat.ZONE_W else restOf(wornSkin(key))
    private fun tallOf(key: String): Int = if (key == CAT && catShown()) RpgCat.ZONE_H
        else art.palLook(shownSkin(key)).let { it.idle.restH * it.fine / RpgArt.TEAM_FINE + it.lift }

    /**
     * Où se tient chacun : la file derrière le héros (le plus récent au plus près, chacun large comme son dessin, le chat
     * avec tout son coin ; sur un écran trop étroit elle se resserre), puis ceux que le joueur a posés, là où il les a mis.
     * Les cachés (l'œil de la taverne) ne se voient pas : ils se battent quand même.
     */
    private fun lineUp() {
        val st = engine.state
        drawn.clear()
        val order = st.pals.reversed().filter { it !in st.palHidden && it !in st.palSpots }
        var need = 0
        for (key in order) need += wideOf(key) + TEAM_GAP
        val start = heroX - TEAM_BEHIND
        val room = (start - 4).coerceAtLeast(1)
        val squeeze = if (need > room) room.toFloat() / need else 1f
        var edge = start.toFloat()
        for (key in order) {
            val i = RpgPals.index(key)
            val wide = wideOf(key)
            palX[i] = (edge - wide * squeeze / 2f).roundToInt()
            palFoot[i] = ground + 1 + if (key == CAT && catShown()) RpgCat.BELOW else 0
            edge -= (wide + TEAM_GAP) * squeeze
            drawn += key
        }
        front = drawn.size
        var n = 0
        for ((key, spot) in st.palSpots) {
            val before = n++ < st.heroAfter
            if (key !in st.pals || key in st.palHidden) continue
            val i = RpgPals.index(key)
            palX[i] = (zoneRight() - spot[0]).coerceIn(ZONE_LEFT, zoneRight())
            palFoot[i] = (ground + 1 - spot[1]).coerceIn(ZONE_TOP, h - 1)
            drawn += key
            if (before) front++
        }
    }

    /**
     * Les compagnons [from] à [end] exclu de [drawn]. Chacun marche, se tient prêt, et joue son geste quand il agit (sauf
     * geste caché d'un toucher, [RpgState.palQuiet] : ses coups portent quand même).
     */
    private fun team(s: PxScreen, phase: RpgEngine.Phase, from: Int, end: Int) {
        val st = engine.state
        val walking = phase == RpgEngine.Phase.WALK
        if (arranging && from == 0) zone(s)
        for (n in from until end) {
            val key = drawn[n]
            val i = RpgPals.index(key)
            val x = palX[i]; val foot = palFoot[i]
            if (key == CAT && catShown()) {
                // Le chat dans son coin ; pendant qu'on range l'équipe, le coin se voit.
                if (arranging) catZone(s, x, foot)
                // Sur une couche à lui, à son rang parmi les figures, éclairé comme la bande.
                val c = figureLayer()
                carry(c)
                if (fullCat()) cat.draw(c, x, foot, time) else catLite.draw(c, x, foot)
                douse(c)
                if (key == held) corners(c, x - RpgCat.ZONE_W / 2 - 2, foot - RpgCat.ZONE_H - 2, RpgCat.ZONE_W + 4, RpgCat.ZONE_H + 5)
                endLayer(c)
                continue
            }
            val look = art.palLook(shownSkin(key))
            val since = engine.sincePal[i]
            val role = RpgPals.ALL[i].role
            // Tenu au doigt, il ne joue pas son coup : il sauterait de côté sous le doigt.
            val acting = phase == RpgEngine.Phase.FIGHT && since < PAL_ACT && key != held && key !in st.palQuiet
            val anim = if (acting) look.act else if (walking) look.run else look.idle
            val sp = if (acting && anim !== look.idle) anim.once(since / PAL_ACT)
                else anim.at(time + i * .17f, if (walking) 12f else if (anim.frames.size <= 2) 4f else 8f)
            // Celui qui frappe au contact, ou une bête, fait un pas en avant.
            val step = if (acting && (role == RpgPalRole.MELEE || role == RpgPalRole.PET)) 3 else 0
            // Celui qui vole ondule.
            val up = if (look.lift > 0) look.lift + (sin(time * 4f + i) * 2f).roundToInt() else 0
            putPal(s, anim, sp, x + step, foot - up, look.fine, flip = false)
            if (key == held) {
                // Les coins de celui qu'on tient : juste au-dessus de lui.
                val c = figureLayer()
                val rw = wideOf(key); val rh = tallOf(key); corners(c, x - rw / 2 - 2, foot - rh - 2, rw + 4, rh + 5)
                endLayer(c)
            }
        }
    }

    /** Le compagnon sous le doigt, celui du dessus d'abord (null : personne). */
    private fun touched(x: Float, y: Float, upTo: Int = drawn.size): String? {
        for (n in (0 until upTo).reversed()) {
            val key = drawn[n]
            val i = RpgPals.index(key)
            val rw = wideOf(key); val rh = tallOf(key)
            if (x < palX[i] - rw / 2f - REACH || x > palX[i] + rw / 2f + REACH || y < palFoot[i] - rh - REACH || y > palFoot[i] + REACH) continue
            return key
        }
        return null
    }

    // ── Réarranger l'équipe ───────────────────────────────────────────────────────────────────

    /**
     * Le joueur range son équipe (le bouton Réorganiser de la taverne) : chaque compagnon se tire au doigt n'importe où
     * derrière le héros ([grab], [drag], [drop]) ; le dernier déplacé passe devant les autres, et devant le héros. Le
     * héros se tire aussi, de gauche à droite : c'est le bord de la zone. La coche, à la place des boutons, valide. Le
     * combat continue.
     */
    var arranging = false
        set(v) { field = v; held = null; heroHeld = false }
    private var held: String? = null
    private var heroHeld = false
    private var holdX = 0f
    private var holdY = 0f

    /** Le bord droit de la zone de l'équipe : juste derrière le héros. */
    private fun zoneRight(): Int = (heroX - ZONE_GAP).coerceAtLeast(ZONE_LEFT)

    /** Le doigt se pose : il prend celui qui est dessous, le plus en avant d'abord (le héros à son rang). Rend vrai s'il tient quelqu'un. */
    fun grab(x: Float, y: Float): Boolean {
        val st = engine.state
        held = null; heroHeld = false
        val heroHit = x >= heroX - 14 && x <= heroX + 16 && y >= ground - 46 && y <= ground + 10
        // Devant le héros, puis le héros, puis derrière lui.
        val key = touched(x, y) ?.takeIf { drawn.indexOf(it) >= front || !heroHit }
        if (key != null) {
            val i = RpgPals.index(key)
            held = key; holdX = palX[i] - x; holdY = palFoot[i] - y
            // Le dernier touché se dessine en dernier, par-dessus le héros aussi.
            val at = st.palSpots.keys.indexOf(key)
            if (at in 0 until st.heroAfter) st.heroAfter--
            val spot = st.palSpots.remove(key) ?: intArrayOf(zoneRight() - palX[i], ground + 1 - palFoot[i])
            st.palSpots[key] = spot
            drag(x, y)
            return true
        }
        // Le héros se tire de gauche à droite, et la zone suit ; touché, il repasse devant tout le monde.
        if (heroHit) {
            heroHeld = true; holdX = heroX - x
            st.heroAfter = st.palSpots.size
            return true
        }
        return false
    }

    fun drag(x: Float, y: Float) {
        val st = engine.state
        if (heroHeld) {
            val before = zoneRight()
            st.heroShift = (x + holdX).roundToInt() - heroHome()
            // Zéro veut dire « à sa place d'origine » : un déplacement garde toujours au moins un pixel d'écart.
            if (st.heroShift == 0) st.heroShift = 1
            layout()
            // Ceux qui sont déjà posés ne bougent pas avec lui (sauf si la zone se referme sur eux).
            val moved = zoneRight() - before
            for (spot in st.palSpots.values) spot[0] += moved
            st.heroShift = heroX - heroHome()
            layout()
            return
        }
        val key = held ?: return
        val spot = st.palSpots[key] ?: return
        spot[0] = zoneRight() - (x + holdX).roundToInt().coerceIn(ZONE_LEFT, zoneRight())
        spot[1] = ground + 1 - (y + holdY).roundToInt().coerceIn(ZONE_TOP, h - 1)
    }

    /** Le doigt se lève ; rend vrai s'il tenait quelqu'un (ou le héros). */
    fun drop(): Boolean = (held != null || heroHeld).also { held = null; heroHeld = false }

    /** Le coin du chat, quand on range l'équipe : un cadre de points, plus discret que celui de toute la zone. */
    private fun catZone(s: PxScreen, cx: Int, bottom: Int) {
        val x0 = cx - RpgCat.ZONE_W / 2; val x1 = x0 + RpgCat.ZONE_W - 1
        val y1 = bottom + 1; val y0 = y1 - RpgCat.ZONE_H
        for (x in x0..x1) if (x and 3 == 0) { s.px(x, y0, PxPal.PALE); s.px(x, y1, PxPal.PALE) }
        for (y in y0..y1) if (y and 3 == 0) { s.px(x0, y, PxPal.PALE); s.px(x1, y, PxPal.PALE) }
    }

    /** Quatre coins jaunes autour de celui que le doigt tient. */
    private fun corners(s: PxScreen, x: Int, y: Int, bw: Int, bh: Int) {
        val c = PxPal.YELLOW; val x1 = x + bw - 1; val y1 = y + bh - 1
        s.rect(x, y, 3, 1, c); s.rect(x, y, 1, 3, c); s.rect(x1 - 2, y, 3, 1, c); s.rect(x1, y, 1, 3, c)
        s.rect(x, y1, 3, 1, c); s.rect(x, y1 - 2, 1, 3, c); s.rect(x1 - 2, y1, 3, 1, c); s.rect(x1, y1 - 2, 1, 3, c)
    }

    /** Pendant le rangement : le cadre en pointillés de la zone où l'on peut poser l'équipe. */
    private fun zone(s: PxScreen) {
        val x0 = ZONE_LEFT - 4; val x1 = zoneRight() + 4; val y0 = ZONE_TOP - 6; val y1 = h - 2
        val on = (time * 8f).toInt()
        for (x in x0..x1) if ((x + on) % 4 < 2) { s.px(x, y0, PxPal.YELLOW); s.px(x, y1, PxPal.YELLOW) }
        for (y in y0..y1) if ((y + on) % 4 < 2) { s.px(x0, y, PxPal.YELLOW); s.px(x1, y, PxPal.YELLOW) }
    }

    /** La largeur d'un compagnon sur la bande, à sa taille. */
    private fun restOf(skin: String): Int = art.palLook(skin).let { maxOf(it.idle.restW, it.run.restW) * it.fine / RpgArt.TEAM_FINE }

    /**
     * Pose l'image [sp] de [anim], les pieds en ([x], [foot]) : sur la bande à sa taille ([fine] = [RpgArt.TEAM_FINE]),
     * sinon sur la couche de l'équipe, chaque pixel en carré de [fine] pixels (son dessin intact).
     */
    private fun putPal(s: PxScreen, anim: PxAnim, sp: PxSprite, x: Int, foot: Int, fine: Int, flip: Boolean) {
        if (fine >= RpgArt.TEAM_FINE) {
            // À la taille de la bande : éclairé comme elle.
            val left = if (flip) x - (sp.w - 1 - anim.ax) else x - anim.ax
            figureSprite(s, sp, left, foot - anim.ay, flip)
            return
        }
        // Plus petit que son dessin : chaque pixel en carré de [fine] quarts de pixel de la bande, sans la pénombre (comme avant).
        val k = RpgArt.TEAM_FINE
        val ax = if (flip) sp.w - 1 - anim.ax else anim.ax
        val f = nextFigure()
        f.sp = sp; f.img = null; f.layer = null
        f.x = (x * k - ax * fine).toFloat() / k; f.y = (foot * k - anim.ay * fine).toFloat() / k; f.unit = fine.toFloat() / k; f.flip = flip
    }

    // ── Les figures ─────────────────────────────────────────────────────────────────────────────────────────────
    //
    // L'équipe, le héros, le chat (1/12/2026, sa demande : celui qu'on tient en réorganisant doit passer par-dessus tout
    // le monde, ce que les couches de finesses différentes empêchaient ; et ces couches coûtaient à effacer et renvoyer
    // à chaque image). Chacun est une figure, posée par la carte graphique par-dessus la bande, dans l'ordre où on les
    // dessine : rien n'est peint sur la bande. Une figure éclairée la nuit l'est sur son petit dessin à elle, avec
    // exactement l'éclairage de la bande ; ce dessin n'est refait (et renvoyé) que s'il change.

    /** Une figure : un dessin tel quel ([sp]), ou éclairé ([img]), ou une couche de la bande entière ([layer]). */
    class Figure {
        var sp: PxSprite? = null
        var img: PxScreen? = null
        var layer: PxScreen? = null
        /** Le coin haut gauche, en pixels de la bande, et la taille d'un pixel du dessin en pixels de la bande. */
        var x = 0f; var y = 0f; var unit = 1f
        var flip = false
        /** Le dessin éclairé vient d'être refait : à renvoyer à la carte graphique. */
        var fresh = true
        internal var key = 0L
        internal var drawn: PxSprite? = null
    }

    val figures = ArrayList<Figure>()
    var figureCount = 0
        private set
    private val layerPool = ArrayList<PxScreen>()
    private var figureLayers = 0

    private fun nextFigure(): Figure {
        val f = figures.getOrNull(figureCount) ?: Figure().also { figures += it }
        figureCount++
        return f
    }

    /**
     * [sp] posé en ([left], [top]) de [on], éclairé comme lui : la bande, ou ([k] > 1) une sonde qui porte l'éclairage
     * d'une couche [k] fois plus fine ([lightProbe]).
     */
    private fun figureSprite(on: PxScreen, sp: PxSprite, left: Int, top: Int, flip: Boolean, k: Int = 1) {
        val f = nextFigure()
        f.layer = null
        f.x = left.toFloat() / k; f.y = top.toFloat() / k; f.unit = 1f / k; f.flip = flip
        if (!on.lit) { f.sp = sp; f.img = null; return }
        f.sp = null
        val img = f.img?.takeIf { it.w == sp.w && it.maxH >= sp.h } ?: PxScreen(sp.w, sp.h, sp.h).also { f.img = it; f.drawn = null }
        img.resize(sp.h)
        img.takeLight(on, left, top)
        val key = img.lightKey() xor (if (flip) 0x5DEECE66DL else 0L)
        if (f.drawn === sp && f.key == key) { f.fresh = false; return }
        img.clear(0)
        img.blit(sp, 0, 0, flipX = flip)
        f.drawn = sp; f.key = key; f.fresh = true
    }

    /** Porte l'éclairage d'une couche plus fine que la bande pour [figureSprite] ([carry] à sa finesse). */
    private val lightProbe = PxScreen(1, 1, 1)

    /**
     * Le monstre plus fin que la bande, en figure ([foeLater]) : son image [sp] de [pose], les pieds en ([cx], [foot]) à la
     * finesse [k], éclairé comme les personnages.
     */
    private fun foeFigure(pose: PxAnim, sp: PxSprite, cx: Int, foot: Int, k: Int) {
        carry(lightProbe, k)
        figureSprite(lightProbe, sp, cx - pose.ax, foot * k - pose.ay, false, k)
        douse(lightProbe)
    }

    /** Le monstre fin à poser après l'équipe (par-dessus tout le monde, sauf quand le héros frappe) : null sinon. */
    private var foeLater: PxAnim? = null
    private var foeLaterSp: PxSprite? = null
    private var foeLaterX = 0; private var foeLaterFoot = 0; private var foeLaterK = 1

    /** Une couche de la bande entière, vide, à son rang parmi les figures : on y dessine, puis [endLayer]. */
    private fun figureLayer(): PxScreen {
        val c = layer(layerPool.getOrNull(figureLayers), w, h)
        if (figureLayers < layerPool.size) layerPool[figureLayers] = c else layerPool += c
        figureLayers++
        wipe(c)
        val f = nextFigure()
        f.sp = null; f.img = null; f.layer = c
        return c
    }

    /** Fin du dessin sur la couche [c] ([figureLayer]) : ses lignes à envoyer. */
    private fun endLayer(c: PxScreen) = markRows(c)

    private fun hero(s: PxScreen, phase: RpgEngine.Phase) {
        covering(s) { fighter(s, phase) }
        val left = heroX - 11; val wide = 22
        if (phase != RpgEngine.Phase.DOWN) bar(s, left, ground + BAR, wide, (engine.heroHp / engine.stats.hp).toFloat(), PxPal.GREEN)
        // Le bouclier du pouvoir Barrière : sa jauge sous la barre de vie, sans bulle sur le héros.
        if (phase == RpgEngine.Phase.FIGHT && engine.barrier > 0.0) {
            val full = engine.stats.hp * engine.stats.power(RpgPower.BARRIER)
            if (full > 0.0) under(s, left, wide, (engine.barrier / full).toFloat(), PxPal.CYAN)
        }
    }

    /** Le héros : il marche, frappe à son rythme, encaisse les coups du monstre. */
    private fun fighter(s: PxScreen, phase: RpgEngine.Phase) {
        val look = look
        val strike = engine.sinceStrike
        var x = heroX
        if (phase == RpgEngine.Phase.FIGHT && engine.sinceFoeStrike < .1f) x -= 2
        val before = lastStrike
        lastStrike = strike
        if (phase == RpgEngine.Phase.DOWN) {
            // À terre : il se recroqueville sous sa cape et clignote avant de se relever.
            // L'habit qui a une chute la joue d'abord, une fois ; celui qui sait se relever le fait au lieu de clignoter.
            heroBusy = false; heroWalking = false
            val fall = look.fall
            val rise = look.rise
            val up = RpgEngine.DOWN_TIME - RISE_TIME
            if (fall != null && engine.phaseTime < FALL_TIME) heroPut(s, look, fall, fall.once(engine.phaseTime / FALL_TIME), x)
            else if (rise != null && engine.phaseTime >= up) heroPut(s, look, rise, rise.once((engine.phaseTime - up) / RISE_TIME), x)
            else if (rise != null || engine.phaseTime < RpgEngine.DOWN_TIME - .5f || (engine.phaseTime * 12).toInt() and 1 == 0)
                heroPut(s, look, look.hurt, look.hurt.frames[look.hurt.frames.size - 1], x)
        } else {
            val anim: PxAnim; val sp: PxSprite
            if (phase != RpgEngine.Phase.FIGHT) actAnim = null
            val act = actAnim
            when {
                phase == RpgEngine.Phase.WALK -> { anim = look.run; sp = anim.at(time, 16f) }
                // Shaia : son coup, à sa vitesse ([startAct]).
                act != null && time - actStart < actSpan(act) -> {
                    anim = act; sp = act.frames[1 + ((time - actStart) * FINE_SLASH_FPS).toInt().coerceIn(0, act.frames.size - 2)]
                }
                // Le coup : il se fend, l'épée tendue, puis revient en garde.
                !look.paced && phase == RpgEngine.Phase.FIGHT && strike < slashSpan(slashFor(strikes + if (strike < before) 1 else 0)) -> {
                    // Un nouveau coup commence quand son chrono repart de zéro : on les compte pour alterner les dessins.
                    if (strike < before) strikes++
                    anim = slashFor(strikes)
                    val span = slashSpan(anim)
                    sp = anim.frames[1 + (strike / span * (anim.frames.size - 1)).toInt().coerceAtMost(anim.frames.size - 2)]
                }
                phase == RpgEngine.Phase.FIGHT && engine.sinceFoeStrike < HIT_SHOWN -> {
                    // Celui qui a un bouclier pare un coup sur deux (au hasard) ; les autres poses alternent.
                    val guard = look.guard
                    if (guard != null && RpgArt.HeroLook.mix(foeHits, 3) < GUARD_SHARE) {
                        anim = guard; sp = guard.frames[(engine.sinceFoeStrike / HIT_SHOWN * guard.frames.size).toInt().coerceIn(0, guard.frames.size - 1)]
                    } else { anim = look.hurt; sp = anim.frames[look.hits[Math.floorMod(foeHits, look.hits.size)]] }
                }
                else -> { anim = look.idle; sp = anim.at(time, 6f) }
            }
            heroWalking = phase == RpgEngine.Phase.WALK
            heroBusy = !heroWalking && anim !== look.idle && anim !== look.hurt && anim !== look.guard
            heroPut(s, look, anim, sp, x)
        }
    }

    /**
     * Pose l'image [sp] du héros, les pieds en ([x], sol) : sur la bande, ou sur sa couche fine ([heroFine]) quand il
     * est dessiné plus fin qu'elle.
     */
    private fun heroPut(s: PxScreen, look: RpgArt.HeroLook, anim: PxAnim, sp: PxSprite, x: Int) {
        val f = heroFine
        val k = f?.let { it.w.toFloat() / s.w } ?: 1f
        if (look.grain <= 1f || f == null || !heroFined) {
            val left = x - anim.ax; val top = ground + 1 - anim.ay
            figureSprite(s, sp, left, top, false)
            // Il frappe un monstre fin : sa place percée dans la couche du monstre, son coup passe devant.
            overFoe?.let { pierceSprite(it, s, sp, left, top, 1f) }
            if (look.sparkRamp != null) { val c = figureLayer(); sparkle(c, look, sp, x, ground + 1, 1f); endLayer(c) }
            else sparkle(s, look, sp, x, ground + 1, 1f)
            return
        }
        val fx = (x * k).roundToInt(); val fy = ((ground + 1) * k).roundToInt()
        carry(f, k)
        anim.put(f, sp, fx, fy)
        douse(f)
        // Après la lumière de la scène : elles brillent même la nuit.
        sparkle(f, look, sp, fx, fy, k)
        // Il frappe un monstre fin : sa place percée dans la couche du monstre, son coup passe devant.
        overFoe?.let { pierceSprite(it, s, sp, fx - anim.ax, fy - anim.ay, k) }
        heroBelow = true
    }

    /** Les étincelles de son épée selon la rareté de l'arme ([RpgBladeSparks]), autour de l'image [sp] posée les pieds en ([x], [foot]) sur [on]. */
    private fun sparkle(on: PxScreen, look: RpgArt.HeroLook, sp: PxSprite, x: Int, foot: Int, grain: Float) {
        val dt = time - sparkTime
        sparkTime = time
        val ramp = look.sparkRamp ?: run { sparks.clear(); return }
        sparks.step(dt, look.sparkLevel, look.dots(sp), x.toFloat(), foot.toFloat(), grain, heroBusy, heroWalking)
        sparks.draw(on, ramp)
    }

    private fun bar(s: PxScreen, x: Int, y: Int, width: Int, ratio: Float, color: Int) {
        s.rect(x - 1, y - 1, width + 2, 4, PxPal.BLACK)
        s.rect(x, y, width, 2, PxPal.SLATE)
        s.rect(x, y, (width * ratio.coerceIn(0f, 1f)).roundToInt(), 2, color)
    }

    /** Une seconde jauge collée sous une barre de vie, cernée de noir comme elle : le bouclier du héros, le temps face au monstre. */
    private fun under(s: PxScreen, x: Int, width: Int, ratio: Float, color: Int) {
        val y = ground + BAR + 3
        s.rect(x - 1, y - 1, width + 2, 4, PxPal.BLACK)
        s.rect(x, y, width, 2, PxPal.SLATE)
        if (ratio > 0f) s.rect(x, y, (width * ratio.coerceAtMost(1f)).roundToInt().coerceAtLeast(1), 2, color)
    }

    /** L'écart entre deux boutons de la colonne : ils s'espacent un peu quand la bande est plus haute. */
    /**
     * Les boutons de la colonne, de haut en bas : le sac, la carte des décors, le coffre. Seul le sac avec un seul bouton
     * (options) ; pas de carte tant qu'aucun décor n'est gagné (sa demande du 28/11/2026).
     */
    private fun buttonCount(): Int = if (engine.state.oneIcon) 1 else if (engine.state.skins.isEmpty()) 2 else 3

    private fun buttonStep(): Int = ((h - 4) / 4).coerceIn(16, 20)

    /**
     * Où sont dessinés l'or, le minerai et la poussière dans la ligne du haut (x puis y, en pixels de la bande) : c'est
     * là que file le butin d'un monstre ([loot]).
     */
    private val lootAt = intArrayOf(LEFT + 3, TOP + 3, LEFT + 3, TOP + 3)

    /**
     * Le butin [what] ([GOLD_LOOT]…) qui jaillit de ([x], [y]) et file vers son compteur, en [count] formes dessinées
     * en code : des pièces d'or qui tournent, des étoiles.
     */
    private fun loot(what: Int, x: Float, y: Float, count: Int, size: Float = 1f, delay: Float = 0f) {
        val ramp = if (what == GOLD_LOOT) RpgAuraFx.COINS else RpgAuraFx.STARRY
        val shape = if (what == GOLD_LOOT) PxVfx.COIN else PxVfx.STAR
        vfx.collect(x, y, lootAt[what * 2].toFloat(), lootAt[what * 2 + 1].toFloat(), ramp, shape, count, size, delay)
    }

    /** Où en est la ligne des ressources pendant qu'elle s'écrit, en pixels de la bande : la prochaine place, et le bord à ne pas dépasser. */
    private var penX = 0
    private var penY = 0
    private var penEnd = 0

    /**
     * L'interface de la bande, posée sur sa couche fine ([hud], à la finesse de l'écran) : en haut à gauche la ligne
     * des ressources (l'or, le minerai, la poussière), qui continue dessous si la place manque ; en haut au milieu
     * (jamais sous la colonne des boutons) l'étage, les vagues jusqu'au boss et son crâne ; le
     * long du bord droit la colonne des boutons. Les icônes viennent des packs (`objets/interface_bande`), cernées d'un
     * trait noir d'un de leurs points ; les chiffres sont ceux de la police de la bande, en points plus petits que ses
     * pixels. La mise en page se compte en pixels de la bande ; seule la jauge des vagues est dessinée sur la bande.
     */
    private fun hudLayer(s: PxScreen) {
        val st = engine.state
        val p = hud.px
        val blink = (time * 3f).toInt() and 1 == 0
        // La colonne : le sac, la carte des décors, le coffre de la boutique. Un bouton qui a du nouveau clignote en jaune.
        val step = buttonStep()
        val mid = w - 3 - COLUMN / 2
        fun button(k: Int, name: String, news: Boolean) {
            val sp = icon(name, if (news && blink) PxPal.YELLOW else 0)
            hud.center(sp, mid * p, (2 + k * step + 7) * p, RpgHud.fit(sp, BUTTON_ICON * p))
        }
        // Une nouvelle Mythique : derrière le sac, un halo rouge qui bat comme un cœur ; des étincelles rouges en
        // jaillissent (couche des effets). Le clignotement de la meilleure pièce s'efface devant lui.
        if (newMythic) {
            val bag = icon("bag")
            val k = RpgHud.fit(bag, BUTTON_ICON * p)
            val beat = sin(time * 5f).let { it * it }
            hud.center(redHalo(bag), mid * p, (2 + 7) * p, k * (1.08f + .12f * beat))
        }
        // Une meilleure pièce dans le sac : il clignote comme les autres boutons (une nouvelle Mythique a son halo rouge).
        // Seul sur la bande (options), il clignote aussi pour une boule à paysage à secouer. Un œuf de compagnon à
        // ouvrir à la taverne le fait clignoter aussi.
        if (arranging) art.sprite("check", 2).let { hud.center(it, mid * p, (2 + 7) * p, RpgHud.fit(it, BUTTON_ICON * p)) }
        else if (st.oneIcon) button(0, "bag", (hasBetter || st.globes > 0 || st.eggs > 0) && !newMythic)
        else {
            button(0, "bag", (hasBetter || st.eggs > 0) && !newMythic)
            val buttons = buttonCount()
            if (buttons == 3) button(1, "map", false)
            // Le coffre clignote tant qu'une boule à paysage attend d'être secouée dans l'antre.
            button(buttons - 1, "chest", st.globes > 0)
        }
        val edge = w - BUTTONS - 3
        // Le milieu d'une ligne du haut, en pixels de l'écran.
        val rowMid = (TOP * 2 + 7) * p / 2
        val floor = label(FLOOR, st.floor.toDouble())
        val floorW = ceilDiv(floor.w * p, p)
        // Le boss, au bout : toujours affiché, sans clignoter. Rouge sur l'étage dont le boss a battu le héros, grisé
        // tant que le héros s'entraîne après une autre défaite.
        val skull = icon("skull", if (st.bossLost == st.floor) PxPal.RED else if (st.pushing) 0 else PxPal.GREY)
        val skullK = RpgHud.fit(skull, SKULL_ICON * p)
        val skullW = ceilDiv(skull.w * skullK, p)
        // Les vagues ordinaires : une fine barre, deux pixels par vague, un cran noir toutes les cinq vagues.
        val gauge = (RpgRules.WAVES - 1) * 2 + (RpgRules.WAVES - 2) / 5
        val climb = floorW + 4 + gauge + 2 + skullW
        // En haut au milieu, ou en bas à gauche (options) : la ligne des ressources a alors tout le haut pour elle.
        val low = st.climbLow
        val climbTop = if (low) h - BOTTOM - 7 else TOP
        val climbMid = if (low) (climbTop * 2 + 7) * p / 2 else rowMid
        val climbAt = if (low) LEFT else minOf((w - climb) / 2, edge - climb)
        var x = climbAt
        hud.put(floor, x * p, climbMid - TEXT_H * p / 2, p)
        x += floorW + 4
        s.rect(x - 2, climbTop, gauge + 3, 7, PxPal.BLACK)
        for (i in 1 until RpgRules.WAVES) {
            s.rect(x, climbTop + 2, 2, 3, if (i < st.wave) PxPal.YELLOW else if (i == st.wave) PxPal.WHITE else PxPal.GREY)
            x += 2
            if (i % 5 == 0 && i < RpgRules.WAVES - 1) x += 1
        }
        hud.center(skull, (x + 2) * p + skull.w * skullK / 2, climbMid, skullK)
        // À gauche : l'or, la poussière. La première ligne s'arrête avant l'étage (s'il est en haut).
        penX = LEFT; penY = TOP; penEnd = if (low) edge else climbAt - SPACE
        val coinAt = resource("coin", 0, st.gold, edge)
        // Or seul : tout le butin va se ranger avec l'or (le détail complet est en haut du panneau).
        for (k in 0 until 2) { lootAt[k * 2] = coinAt; lootAt[k * 2 + 1] = TOP + 3 }
        if (!goldOnly) {
            lootAt[DUST_LOOT * 2] = resource("dust", 2, st.dust.toDouble(), edge); lootAt[DUST_LOOT * 2 + 1] = penY + 3
        }
    }

    private fun ceilDiv(a: Int, b: Int): Int = (a + b - 1) / b

    /** Les points de la police des compteurs, en pixels de l'écran : un peu plus petits que ceux de la bande. */
    private fun textK(): Int = maxOf(1, hud.px * 2 / 3)

    /**
     * Écrit une ressource à la suite de la ligne : son icône, puis son compte. Si elle ne tient plus, elle passe
     * à la ligne dessous, qui peut aller jusqu'à [edge]. Rend le milieu de son icône, en pixels de la bande.
     */
    private fun resource(name: String, k: Int, value: Double, edge: Int): Int {
        val p = hud.px
        val sp = icon(name)
        val ik = RpgHud.fit(sp, RES_ICON * p)
        val text = label(k, value)
        val tk = textK()
        val iconW = ceilDiv(sp.w * ik, p)
        val need = iconW + 1 + ceilDiv(text.w * tk, p)
        if (penX > LEFT && penX + need > penEnd) { penX = LEFT; penY += ROW; penEnd = edge }
        val cy = (penY * 2 + 7) * p / 2
        hud.center(sp, penX * p + sp.w * ik / 2, cy, ik)
        hud.put(text, (penX + iconW + 1) * p, cy - TEXT_H * tk / 2, tk)
        val at = penX + iconW / 2
        penX += need + SPACE
        return at
    }

    /**
     * Un compteur de l'interface, dans la police de la bande cernée d'un point noir : refait seulement quand sa valeur
     * change (à chaque image, cela ferait un texte par compteur), puis posé d'un bloc, agrandi, sur la couche fine.
     */
    private class Label { var value = Double.NaN; var sprite: PxSprite? = null }
    /** L'or, une place libre, la poussière, puis l'étage ([FLOOR]). */
    private val labels = Array(4) { Label() }

    private fun label(k: Int, value: Double): PxSprite {
        val l = labels[k]
        l.sprite?.let { if (l.value == value) return it }
        // Les ressources s'écrivent en nombres courts ; l'étage en entier.
        val text = font.prepare(if (k == FLOOR) value.toLong().toString() else format.short(value))
        l.value = value
        // Toujours sur le même brouillon : l'or change à chaque monstre battu.
        val t = draft
        val tw = (font.width(text) + 2).coerceAtMost(t.w)
        t.clear(0)
        for (dy in -1..1) for (dx in -1..1) if (dx != 0 || dy != 0) t.text(font, text, 1 + dx, 1 + dy, PxPal.BLACK)
        t.text(font, text, 1, 1, PxPal.WHITE)
        val px = IntArray(tw * LABEL_H)
        for (y in 0 until LABEL_H) System.arraycopy(t.buf, y * t.w, px, y * tw, tw)
        return PxSprite(tw, LABEL_H, px).also { l.sprite = it }
    }

    private val draft = PxScreen(96, LABEL_H, LABEL_H)

    /** Les icônes de l'interface, cernées de noir, et leurs versions teintées (clignotement, crâne rouge ou gris). */
    private val icons = HashMap<String, PxSprite>()
    private val outlines = java.util.IdentityHashMap<PxSprite, PxSprite>()

    /** L'icône [name] de `objets/interface_bande`, cernée de noir, teinte en [tint] (0 : ses couleurs) sans perdre ses détails. */
    private fun icon(name: String, tint: Int = 0): PxSprite = icons.getOrPut(if (tint == 0) name else "$name/$tint") {
        val sp = outlined(art.ui(name))
        if (tint == 0) sp else PxScreen(sp.w, sp.h, sp.h).let { t ->
            t.clear(0)
            t.blit(sp, 0, 0, PxScreen.tint(tint))
            PxSprite(t.w, t.h, t.buf.copyOf(t.w * t.h))
        }
    }

    /** [sp] cerné d'un trait noir d'un de ses points : il se lit sur tous les décors, clairs ou sombres. */
    private fun outlined(sp: PxSprite): PxSprite = outlines.getOrPut(sp) {
        val t = PxScreen(sp.w + 2, sp.h + 2, sp.h + 2)
        t.clear(0)
        for (dy in -1..1) for (dx in -1..1) if (dx != 0 || dy != 0) t.blit(sp, 1 + dx, 1 + dy, PxPal.BLACK)
        t.blit(sp, 1, 1)
        PxSprite(t.w, t.h, t.buf.copyOf(t.w * t.h))
    }

    private fun summary(s: PxScreen, r: RpgReport) {
        val pw = 150.coerceAtMost(w - 8); val ph = 44.coerceAtMost(h - 4)
        val x = (w - pw) / 2; val y = (h - ph) / 2
        s.rect(x - 1, y - 1, pw + 2, ph + 2, PxPal.BLACK)
        s.rect(x, y, pw, ph, PxPal.NAVY)
        s.frame(x, y, pw, ph, PxPal.STEEL)
        var cx = x + 8; var cy = y + 6
        fun cell(icon: String, text: String, color: Int = PxPal.WHITE) {
            // L'or, les monstres battus (le crâne), le butin (le sac) : les icônes de l'interface, sur sa couche.
            if (icon == "coin" || icon == "skull" || icon == "bag") {
                val sp = icon(icon)
                hud.center(sp, (cx + 3) * hud.px + hud.px / 2, (cy + 3) * hud.px + hud.px / 2, RpgHud.fit(sp, 8 * hud.px))
            } else s.blit(art.sprite(icon), cx, cy)
            s.text(font, text, cx + 10, cy, color, 0, 1, PxPal.BLACK)
            cx += pw / 2 - 4
            if (cx > x + pw - 30) { cx = x + 8; cy += 12 }
        }
        cell("clock", reportClock, PxPal.CREAM)
        cell("skull", format.short(r.kills.toDouble()))
        cell("coin", "+" + format.short(r.gold), PxPal.YELLOW)
        cell("bag", "+" + r.items, if (r.bestRarity >= 0) RpgArt.rarityColor(r.bestRarity) else PxPal.WHITE)
        if (r.floors > 0) cell("stairs", "+" + r.floors)
    }

    companion object {
        /** La jonction entre deux décors, quand l'un arrive par la droite : tramée sur autant de pixels de chaque côté. */
        const val SEAM = 8
        /** Le temps que met la jonction à traverser la bande, en secondes. */
        const val SEAM_TIME = 1f
        /** Ce que rend [tap] quand le toucher vise un bouton de la bande. */
        const val BAG = 1
        const val MAP = 2
        const val SHOP = 3
        /** La coche du rangement de l'équipe : c'est fini. */
        const val DONE = 5
        /** Le seul monde où l'on se bat : la Prairie (son décor de base, ses monstres). */
        private val HOME = RpgWorld.PRAIRIE.ordinal
        /** Le bouton invisible du coin haut gauche, en pixels du jeu. */
        private const val SWITCH_W = 40
        private const val SWITCH_H = 16
        /** Où se tient le héros, en part de la largeur. */
        private const val HERO_AT = .7f
        /** La place gardée à droite du héros pour le monstre, même sur un écran étroit (le plus gros boss fait 100 pixels). */
        private const val FOE_ROOM = 130
        /** La marche : le décor garde sa vitesse sur ce début de la durée, puis ralentit jusqu'à l'arrêt, en même temps que le monstre arrive. */
        private const val WALK_CRUISE = .35f
        /** La durée d'une image de l'entrée en scène d'un monstre ([RpgArt.Acts.intro]), en secondes. */
        private const val INTRO_FRAME = .08f
        /** Durée du coup d'épée du héros, en secondes. */
        private const val SLASH_TIME = .34f
        /** La durée de la chute d'un héros qui en a une, au début de la phase à terre. */
        private const val FALL_TIME = .6f
        /** Le temps qu'il met à se relever, à la fin de la phase à terre, quand il sait le faire (Shaia). */
        private const val RISE_TIME = .55f
        /** Un héros dessiné plus fin que la bande (Shaia) joue ses coups à cette cadence, sans jamais les accélérer. */
        private const val FINE_SLASH_FPS = 13f
        private const val FINE_SLASH_MAX = .8f
        /** La chance d'un coup spécial de Shaia : d'ordinaire, face à un boss, juste après un toucher, et les deux. */
        private const val SPECIAL_BASE = .2f
        private const val SPECIAL_BOSS = .4f
        private const val SPECIAL_TAP = .55f
        private const val SPECIAL_BOSS_TAP = .7f
        /** Combien de temps après un toucher du joueur les gros coups restent plus fréquents. */
        private const val TAP_BOOST_TIME = 2.5f
        /** Deux coups au toucher à moins de ce temps l'un de l'autre font une série ([RpgTapShapes]) ; au-delà, elle s'arrête. */
        private const val COMBO_GAP = .7f
        /** Le temps qu'un héros montre qu'il encaisse un coup, et la part des coups qu'il pare quand il a un bouclier. */
        private const val HIT_SHOWN = .25f
        private const val GUARD_SHARE = .5f
        /** La part de la silhouette du monstre, de chaque bord, où aucun coup ne porte (le vide autour de son dessin). */
        private const val HIT_EDGE = .18f
        /** À partir de cette hauteur, un monstre vole : il ondule et n'a pas d'ombre au sol. */
        private const val FLY = 20
        /** La hauteur de la ligne des compteurs : les nombres qui sautent du monstre ne partent pas de plus haut. */
        private const val HUD = 15
        /** Les barres de vie, sous les pieds : à combien de pixels sous le bord du chemin. */
        private const val BAR = 5
        /** La ligne des compteurs : son bord gauche, le haut de ses textes, l'écart entre deux compteurs. */
        private const val LEFT = 4
        private const val TOP = 4
        /** La marge sous la jauge de l'étage quand elle est posée en bas de la bande (options). */
        private const val BOTTOM = 4
        private const val SPACE = 6
        /**
         * La taille visée des icônes de l'interface, en pixels de la bande : les boutons, le crâne du boss, les
         * ressources ([RpgHud.fit] prend le facteur entier le plus proche). [ROW] : d'une ligne de ressources à l'autre.
         */
        private const val BUTTON_ICON = 14
        private const val SKULL_ICON = 8
        private const val RES_ICON = 8
        /** Les sortes de butin qui filent vers les compteurs ([loot]) : leur rang dans la ligne du haut. */
        private const val GOLD_LOOT = 0
        private const val DUST_LOOT = 1
        /**
         * Le butin ([Drop]) : sa taille en vol et en présentation (pixels de la bande), le temps de sa sortie, de son
         * vol vers le sac, de son arrivée au milieu ; de combien il monte en sortant ; l'écart entre deux pièces
         * tombées ensemble ; combien de temps une Épique, une Légendaire, une Mythique restent présentées (sa demande).
         */
        private const val PI = 3.1415927f
        /** La finesse de la couche du médaillon ([over]) : trois points par pixel de la bande. */
        private const val OVER_FINE = 3
        /** Une pièce démontée dès sa chute reste ce temps en l'air, puis éclate en minerai. */
        private const val SHATTER = .35f
        /** Le rang de la Mythique parmi les raretés, et le rouge des étincelles du sac quand il en tient une nouvelle. */
        private const val MYTHIC = 5
        private val RED_RAMP = PxVfx.tint(0xFFFF3A30.toInt())
        private const val LOOT_ICON = 30
        private const val SHOW_ICON = 39
        private const val POP = .4f
        private const val TO_BAG = .65f
        /** Le temps qu'une pièce ordinaire reste en l'air, à sa taille, avant de filer au sac. */
        private const val HANG = .35f
        private const val SHOW_POP = .4f
        private const val POP_RISE = 10f
        private const val STAGGER = .12f
        private val SHOW_HOLD = floatArrayOf(0f, 0f, 0f, 1f, 1.5f, 2.5f)
        private const val ROW = 11
        /** La hauteur des chiffres de l'interface cernés de noir, en points de la police ; le rang de l'étage dans les compteurs. */
        private const val TEXT_H = 9
        private const val FLOOR = 3
        /** La largeur de la colonne des boutons, le long du bord droit, et celle de sa zone de toucher. */
        private const val COLUMN = 14
        const val BUTTONS = COLUMN + 5
        private val AURA = RpgArt.AURA
        /** La hauteur d'un compteur dessiné avec son trait noir. */
        private const val LABEL_H = 10
        /**
         * Les chiffres qui jaillissent ([number]) : leur point en pixels de la bande (un coup, un grand coup), leur
         * élan vers le haut et leur chute (pixels de la bande par seconde), leur écart de côté, le temps de leur bond
         * en grossissant ; ceux qui sortent à moins de [NUM_STACK_TIME] seconde se décalent de [NUM_STACK_GAP] pixels,
         * jusqu'à [NUM_STACK] étages. Le blanc garde un dégradé gris bleuté.
         */
        const val NUM_SIZE = .85f
        const val NUM_BIG = 1.3f
        const val NUM_JUMP = 44f
        const val NUM_FALL = 95f
        const val NUM_DRIFT = 7f
        const val NUM_POP = .07f
        const val NUM_STACK_TIME = .15f
        const val NUM_STACK_GAP = 7f
        const val NUM_STACK = 3
        const val NUM_WHITE_MID = 0xFFE4EAF4.toInt()
        const val NUM_WHITE_LOW = 0xFFA9B6CC.toInt()
        const val NUM_LIGHT_RIM = 0xFFC8CAD8.toInt()
        /** Le coffre qui passe : jusqu'où le doigt le prend, de part et d'autre de son milieu et vers le haut. */
        private const val CHEST_REACH = 24
        /** La file des compagnons : à tant de pixels derrière le héros, un écart entre deux, la place de l'œuf. */
        private const val TEAM_BEHIND = 16
        private const val TEAM_GAP = 2
        /** La zone où ranger l'équipe : à tant de pixels derrière le héros, du bord gauche, du haut ; la marge du doigt. */
        private const val ZONE_GAP = 10
        private const val ZONE_LEFT = 6
        private const val ZONE_TOP = 14
        private const val REACH = 3f
        /** Déplacé par le joueur, le héros reste à tant de pixels du bord gauche, et de la place du monstre. */
        private const val HERO_MIN = 70
        private const val FOE_MIN = 100
        /** La lanterne de la villageoise : sa flamme par rapport à ses pieds, et jusqu'où elle éclaire. */
        private const val LADY_LAMP_X = 7
        private const val LADY_LAMP_UP = 13
        private const val LADY_LIGHT = 150
        /** La lueur du soin : portée, couleur, durée ; le soin sur le héros : sa hauteur, et son retard sur celui de la soigneuse. */
        private const val HEAL_LIGHT = 46
        private const val HEAL_COLOR = 0x9CFF8C
        private const val HEAL_GLOW = .7f
        private const val HEAL_HIGH = 40f
        private const val HEAL_DELAY = .15f
        /** Le compagnon qui vit dans son coin quand il porte l'apparence [CAT_SKIN]. */
        private const val CAT = "cat"
        /** La durée du geste d'un compagnon qui agit. */
        private const val PAL_ACT = .45f
        /** Le portail se touche jusqu'à tant de pixels de son milieu, et un peu au-dessus et au-dessous de son dessin. */
        private const val PORTAL_REACH = 20
        private const val PORTAL_MARGIN = 6
        private const val CHEST_TALL = 36
        /** Durée de la morsure ou du coup de langue du mimic, en secondes. */
        private const val BITE_TIME = .7f
        private const val BITE_LEAD = .5f
        /** La durée de la pose « touché » après un coup critique. */
        private const val HURT_TIME = .4f
        /**
         * La teinte d'un personnage touché (héros comme monstre) : un rouge sang sombre, pourpre, qui ne brille pas ; il
         * garde ses détails (ses plus clairs prennent cette couleur, ses ombres un quart).
         */
        /** Un zombie : la durée de son coup (au plus), la cadence de sa course, et tous les combien de secondes son repos peut changer. */
        private const val ATTACK_TIME = .85f
        /** Le plus de lumières du premier plan à la fois (aura, phénix, coups, sorts). */
        private const val CARRIED = 10
        /** La lueur d'un monstre à aura, au-delà de sa moitié de taille, en pixels de la bande. */
        private const val AURA_LIGHT = 26
        /** La lueur du phénix : portée et couleur. */
        private const val LEVEL_LIGHT = 56
        private const val LEVEL_COLOR = 0xFFE070
        /** La lueur d'un effet qui brille, au-delà de sa taille, et celle d'un sort qui vole. */
        private const val BURST_LIGHT = 16
        private const val SHOT_LIGHT = 22
        /** Le moins de pixels clairs pour qu'un effet brille. */
        private const val BRIGHT_MIN = 4
        private const val RUN_FPS = 14f
        private const val IDLE_TURN = 2.5f
    }
}

/**
 * Le décor d'un monde : des bandes du pack qui se répètent et défilent chacune à sa vitesse, des éléments posés
 * de loin en loin, un chemin, la météo. La bande le fait défiler ; la page des décors en tire une image fixe
 * pour chacune de ses tuiles. Les bandes sont calées sur le bas : une bande d'écran plus haute montre plus de ciel.
 */
class RpgBackdrop(private val art: RpgArt, private val dice: Random = Random.Default) {
    /** Attendre les bandes calculées plutôt que de les laisser venir en fond ([PxBand.tile]) : les aperçus. */
    var patient = false
    /**
     * Les couches du décor sont gardées d'une image à l'autre ([RpgDeck.cached]) : une couche qui n'a pas bougé n'est ni
     * redessinée ni renvoyée à la carte graphique, et la nuit est posée par celle-ci (1/12/2026, sa demande : « 9 ms ça
     * reste énorme pour du pixel art »). Donné par la bande, hors des passages d'un décor à l'autre ; faux pour les
     * aperçus des décors.
     */
    var cached = false
    /** Le portail d'un étage bonus à montrer ([RpgEngine.portal]) : de 0 (il entre) à 1 (il sort), négatif sans portail. */
    var portal = -1f
    var portalKind = 0
    /** Où il est passé à la dernière image, en pixels de la bande, pour le toucher : son milieu, son haut, son pied (pied <= haut : pas de portail). */
    var portalMid = 0
        private set
    var portalTop = 0
        private set
    var portalFoot = 0
        private set
    /** Le défilement quand le portail est entré (donné par la bande ; NaN : pas de portail) ; [portalOut] : il est sorti à gauche. */
    var portalFrom = Float.NaN
    var portalOut = false
        private set

    private companion object {
        /** La vitesse de l'animation du portail et le battement de sa lumière (lents : 28/11/2026, cinq fois moins vite). */
        const val PORTAL_FPS = 1.8f
        const val PORTAL_PULSE = .6f
        /** Ses pieds, tant de pixels sous le haut du chemin : cachés derrière ce qui est plus près. */
        const val PORTAL_SINK = 4
        /** Le rayon de sa lumière, en part de sa hauteur. */
        const val PORTAL_GLOW = 1.3f
        /** Les groupes d'un plan tiré au sort : au plus [RUN_CAP] en mémoire, [GAP] pixels entre deux, plus jusqu'à [JITTER]. */
        const val RUN_CAP = 16
        const val GAP = 24
        const val JITTER = 60
        /** Une variante rare ne vient que sur une tuile sur [RARE_EVERY] (jamais deux à l'écran), et [RARE_SHARE] fois sur 256. */
        const val RARE_EVERY = 4
        const val RARE_SHARE = 150
        /** Combien de monstres battus font une journée entière : 100 étages de 10 vagues, même en rebouclant le même. */
        const val KILLS_PER_DAY = 1000L
        /**
         * La brume du cimetière : jusqu'où elle monte au-dessus du sol, jusqu'où elle descend sur le chemin (en pixels de
         * la bande), et la vitesse de son plan (celui des tombes).
         */
        const val FOG_HIGH = 22
        const val FOG_LOW = 4
        const val FOG_SPEED = .8f
        /** Les décors qui dessinent entre leurs bandes autre chose que des nuages ([between]). */
        val BETWEEN_SKINS = setOf("ville_neon", "fonds_marins", "epaves")
        /** Le pas du plan des nuages calculés ([PxClouds]). */
        const val CLOUD_SPEED = .02f
        /**
         * Les feux follets : combien au plus, la durée d'un tour (allumé puis éteint), la portée de leur lueur, sa couleur,
         * et leur plan (celui des tombes, que leur lueur éclaire, sans toucher le chemin ni le ciel).
         */
        const val SOULS = 4
        /** Les lucioles de la forêt des critters ([placeFlies]). */
        const val FLIES = 22
        const val SOUL_CYCLE = 6.5f
        const val SOUL_LIGHT = 22
        const val SOUL_COLOR = 0x70FFD8
        const val SOUL_DEPTH = 37
        /** Un feu fume à partir de cette portée de lumière (un feu de camp, une forge, pas une torche) ; sa volute fait sa portée sur ceci. */
        const val SMOKE_FIRE = 38
        /**
         * Les feux de camp du pack de devkidd (`objets/feux`) : leur nom commence ainsi. Leur fumée est [CAMP_SMOKE] fois
         * plus grosse que celle d'un autre feu, et part à [CAMP_SMOKE_FROM] de la hauteur du dessin (0 : le haut).
         */
        const val CAMP_FIRE = "camp_fire"
        const val CAMP_SMOKE = 2f
        const val CAMP_SMOKE_FROM = .5f
        /** Elle monte trois fois plus lentement que celle d'un autre feu (sa demande : plus grosse, elle filait trop vite). */
        const val CAMP_SMOKE_SPEED = 1f / 3f
        const val SMOKE_REF = 44f
        /** Les ronds d'une goutte sur le chemin, sous l'averse : leur durée, leurs tons. */
        const val DROP_TIME = .55f
        val RAIN = intArrayOf(PxPal.GREY, PxPal.PALE, PxPal.WHITE)

        /**
         * Une journée, qui se referme sur elle-même. Par ligne : la part de la journée (0 à 1), la lumière du haut du
         * ciel puis celle du sol (rouge, vert, bleu, jamais plus de 1 : rien ne devient plus clair qu'en plein jour),
         * la part des étoiles. Entre deux lignes tout glisse : long jour, soir doré, crépuscule, longue nuit, aube.
         */
        val DAY = floatArrayOf(
            0f, 1f, 1f, 1f, 1f, 1f, 1f, 0f,
            .30f, 1f, 1f, 1f, 1f, 1f, 1f, 0f,
            .40f, .84f, .80f, .86f, 1f, .86f, .66f, 0f,
            .48f, .50f, .42f, .68f, .92f, .60f, .56f, .3f,
            .56f, .20f, .26f, .50f, .36f, .44f, .72f, 1f,
            .84f, .20f, .26f, .50f, .36f, .44f, .72f, 1f,
            .91f, .46f, .48f, .74f, .90f, .68f, .66f, .2f,
            1f, 1f, 1f, 1f, 1f, 1f, 1f, 0f)
        const val DAY_ROW = 8
        /** Combien d'étoiles au plus fort de la nuit. */
        const val STARS = 60
        const val STAR_PALE = 0xFFBFD0FF.toInt()
        const val STAR_DIM = 0xFF8494C0.toInt()
        /** Le champ d'étoiles ([starField]) : sa largeur en pixels de la bande, ses rangs de hauteur, l'écart minimum entre deux. */
        const val STAR_FIELD = 640
        const val STAR_ROWS = 64
        const val STAR_GAP = 5
        /** La part de la lumière du sol que prennent les personnages : ils s'assombrissent la nuit, moins que le décor. */
        const val CAST_SHARE = .6f
        /** La part de la teinte de la nuit (le bleu) que gardent les personnages : 0, gris pur ; 1, tout le bleu du décor. */
        const val CAST_TINT = .2f

        /** Le mauvais temps des autres mondes : de quelle part à quelle part de la journée, et combien dure sa montée. */
        const val STORM_FROM = .45f
        const val STORM_TO = .80f
        const val STORM_RAMP = .07f
        /** Sa lumière au plus fort, par monde (Forêt, Grotte, Désert, Glace, Volcan) : le haut du ciel, puis le sol. */
        val STORM_LIGHT = floatArrayOf(
            .52f, .58f, .68f, .66f, .72f, .80f,
            .62f, .64f, .80f, .70f, .72f, .86f,
            .92f, .76f, .54f, .88f, .72f, .52f,
            .78f, .82f, .92f, .84f, .88f, .96f,
            .66f, .36f, .36f, .98f, .74f, .62f)
        val SAND = PxPal.of('s')
        /** La lumière des lucioles vertes et bleues, et celle d'une bombe de lave. */
        const val FIREFLY_LIME = 0xB4FF78
        const val FIREFLY_CYAN = 0x78DCFF
        const val LAVA_LIGHT = 0xFF9040
        /** Le plus de lumières des personnages et des effets ([lamp]) à la fois. */
        const val LAMPS = 12
        /** Le plus de lumières du décor qui atteignent les personnages ([reach]). */
        const val REACH = 8
        /**
         * La profondeur d'un plan, en pixels de la bande : un plan qui défile à la vitesse v est à (1/v − 1) × DEPTH_PX
         * derrière le chemin. Les arbres de la Prairie (v = 0,6) sont à 100 pixels, hors de portée de la lanterne ; au-delà
         * d'une vitesse de 0,37 tout est au lointain (255).
         */
        const val DEPTH_PX = 150f
        /**
         * Jusqu'où portent en profondeur les lumières du premier plan (la lanterne) : les tombes du cimetière (37) un peu,
         * les arbres de la Prairie (100) jamais.
         */
        const val FRONT_DEEP = 90
        /** Le plan à partir duquel une couleur de flamme peinte garde sa clarté la nuit ([PxLight.emits]) : tout sauf le premier plan. */
        const val EMIT_DEPTH = 1

        /** Le plan d'un élément qui défile à [speed] fois la vitesse du chemin : 0 pour le chemin, 255 pour le lointain. */
        fun depthOf(speed: Float): Int = if (speed >= 1f) 0 else if (speed <= 0f) 255 else minOf(255f, (1f / speed - 1f) * DEPTH_PX).toInt()
        /** Dans le décor le plus sombre (pénombre 1), de combien la lanterne éclaire son sol au-delà du dessin ([PxLight.boost]). */
        const val BOOST = .35f
        /**
         * Ce que la pénombre 1 retire au décor et aux personnages, en rouge, vert et bleu : tout tire un peu vers le bleu
         * de la nuit (un bleu devient bleu nuit).
         */
        const val DUSK_RED = .5f
        const val DUSK_GREEN = .45f
        const val DUSK_BLUE = .3f
    }

    private val lamps = IntArray(LAMPS * 4)
    private var lampCount = 0

    /**
     * Une lumière du premier plan, à annoncer avant [draw] (la lanterne d'un compagnon, un sort, l'aura d'un monstre) :
     * elle éclaire le chemin et ce qui défile avec lui à la prochaine image, jamais le lointain, puis s'oublie. Les
     * personnages, dessinés ensuite, la prennent par [PxScreen.lamp].
     */
    fun lamp(x: Int, y: Int, radius: Int, color: Int = PxLight.LANTERN) {
        if (lampCount == LAMPS) return
        val i = lampCount++ * 4
        lamps[i] = x; lamps[i + 1] = y; lamps[i + 2] = radius; lamps[i + 3] = color
    }

    /**
     * Le plan de chaque pixel de la bande ([depthOf] de ce qui l'a peint en dernier : 0 pour le chemin, 255 pour le ciel
     * et le lointain), tenu pendant [scenery] quand l'image peut être éclairée ([marking]). Chaque couche du [deck] a le sien.
     */
    private var depth = ByteArray(0)
    private var marking = false

    /**
     * Les lumières du décor de la dernière image qui atteignent les personnages (un feu au bord du chemin, une torche
     * du premier plan) : x, y, rayon, couleur, écart de plan, pour [RpgScene], [reachCount] d'entre elles.
     */
    val reach = IntArray(REACH * 5)
    var reachCount = 0
        private set

    /** Pose [sp] sur la bande, au plan d'un élément qui défile à [speed] ; quand l'image peut être éclairée, note le plan de ses pixels. */
    private fun put(s: PxScreen, sp: PxSprite, x: Int, y: Int, speed: Float, flipX: Boolean = false) {
        s.blit(sp, x, y, flipX = flipX)
        if (marking) mark(s, depth, sp, x, y, depthOf(speed).toByte(), flipX)
    }

    /** Note le plan [v] des pixels de [sp] posé en ([x], [y]) sur [s], dans [into] (son plan pixel par pixel). */
    private fun mark(s: PxScreen, into: ByteArray, sp: PxSprite, x: Int, y: Int, v: Byte, flipX: Boolean) {
        val x0 = maxOf(0, x); val x1 = minOf(s.w, x + sp.w); val y0 = maxOf(0, y); val y1 = minOf(s.h, y + sp.h)
        val px = sp.px
        for (yy in y0 until y1) {
            val row = (yy - y) * sp.w; val out = yy * s.w
            for (xx in x0 until x1) if (px[row + if (flipX) sp.w - 1 - (xx - x) else xx - x] != 0) into[out + xx] = v
        }
    }

    /**
     * La lumière d'un élément du décor [p] qui vient d'être posé, son dessin [sp] (une image de [a]) en ([x], [y]) sur
     * [on], sa couche ([seg], [k] fois plus fine que la bande), au plan de [speed].
     * Les feux du décor de base ont leur [RpgArt.Prop.light] ; les décors à débloquer, leur [RpgArt.glow].
     * Un grand feu (un feu de camp, une forge, un chaudron) fume : une volute claire monte de sa flamme, sur [on], tirée
     * de [seed] (sa place) et animée par [time]. Elle est posée avant le dessin du feu, qui couvre son pied.
     */
    private fun emit(p: RpgArt.Prop, a: PxAnim, sp: PxSprite, x: Int, y: Int, speed: Float, k: Int, w: Int,
                     on: PxScreen, time: Float, seed: Int, seg: Int) {
        val g = RpgArt.glow(p)
        val flicker = a.frames.indexOf(sp) % 2
        val lx: Int; val ly: Int; val r: Int; val c: Int; val base: Int; val top: Int
        if (g != null) { lx = x + g.x; ly = y + g.y; r = (g.radius + flicker) * k; c = g.color; base = g.radius; top = ly - 4 * k }
        else if (p.light > 0) {
            lx = x + sp.w / 2; ly = if (p.glow != 0) y + 5 else y + sp.h / 2
            r = (p.light + flicker) * k; c = if (p.lightColor != 0) p.lightColor else PxLight.FIRE; base = p.light; top = y + 2 * k
        } else return
        if (lx + r < 0 || lx - r > w * k) return
        // Sur la bande, la fumée prend le plan de son feu : la flamme l'éclaire la nuit, au lieu de la laisser au plan du ciel.
        // Un feu de camp (`objets/feux`, de toutes les couleurs) fume deux fois plus gros, et sa fumée part du milieu de
        // la flamme : le feu, dessiné juste après, la cache, et elle sort de derrière lui.
        val onDeck = seg in 0 until deck.count
        val marked = if (!marking) null else if (onDeck) (if (deck.cached) null else deck.depth(seg)) else depth
        val smoky = p.names[0].startsWith(CAMP_FIRE) || c == PxLight.FIRE && base >= SMOKE_FIRE
        if (smoky && onDeck) deck.direct(seg)
        if (p.names[0].startsWith(CAMP_FIRE)) PxVfx.smoke(on, lx.toFloat(), (y + sp.h * CAMP_SMOKE_FROM).toFloat(), time, seed, PxVfx.ASH,
            CAMP_SMOKE * base / SMOKE_REF * k, speed = CAMP_SMOKE_SPEED, depth = marked, plane = depthOf(speed))
        else if (smoky) PxVfx.smoke(on, lx.toFloat(), top.toFloat(), time, seed, PxVfx.ASH, base / SMOKE_REF * k,
            depth = marked, plane = depthOf(speed))
        // La fumée monte au-dessus du dessin : sur une couche du [deck], ses lignes sont à effacer à l'image suivante.
        if (smoky && onDeck) deck.touch(seg, 0, y + sp.h)
        // Les lumières se comptent en pixels de la bande ; chaque couche du [deck] les reprend à sa finesse.
        val bx = lx / k; val by = ly / k; val br = r / k
        val d = depthOf(speed)
        // Une portée en profondeur plus longue que le rayon ([RpgArt.Prop.deep]) : l'écart de plan compte d'autant moins.
        val far = g == null && p.deep > br
        light.add(bx, by, br, c, d, if (far) p.deep else br, farther = far)
        val gap = if (far) d * br / p.deep else d
        if (gap < br && reachCount < REACH) {
            val i = reachCount++ * 5
            reach[i] = bx; reach[i + 1] = by; reach[i + 2] = br; reach[i + 3] = c; reach[i + 4] = gap
        }
    }

    /** La lumière du moment, relue dans [DAY] : le haut du ciel, le sol, les étoiles. */
    private val sun = FloatArray(DAY_ROW - 1)
    private val starAt = IntArray(STARS)

    /**
     * Le champ d'étoiles, tiré une fois (toujours le même) : par étoile, sa place en largeur sur [STAR_FIELD] pixels,
     * sa hauteur sur [STAR_ROWS] (ramenée au ciel de l'écran), son éclat (0 terne, 1 pâle, 2 blanc) et la vitesse de son
     * scintillement en centièmes (0 : il ne change pas). Deux étoiles ne se touchent jamais.
     */
    private val starField = IntArray(STARS * 4).also { f ->
        val rnd = java.util.Random(0x5EED_57A2L)
        var n = 0
        var tries = 0
        while (n < STARS && tries < 10_000) {
            tries++
            val x = rnd.nextInt(STAR_FIELD); val y = rnd.nextInt(STAR_ROWS)
            if ((0 until n).any { k -> abs(f[k * 4] - x).let { minOf(it, STAR_FIELD - it) } < STAR_GAP && abs(f[k * 4 + 1] - y) < STAR_GAP }) continue
            f[n * 4] = x; f[n * 4 + 1] = y
            f[n * 4 + 2] = rnd.nextInt(10).let { if (it < 3) 0 else if (it < 8) 1 else 2 }
            f[n * 4 + 3] = if (rnd.nextInt(4) == 0) 40 + rnd.nextInt(60) else 0
            n++
        }
    }
    /** L'éclairage de l'image : l'heure ou l'orage pour l'ambiance, les feux et les bougies du décor pour sources. */
    private val light = PxLight()

    /** Les couches de ce décor sous la bande, chacune à sa finesse ([RpgDeck]) : vides pour un décor tout à la finesse de la bande. */
    val deck = RpgDeck()
    private var planFor: RpgArt.WorldLook? = null
    private var plan: RpgDeck.Plan? = null
    private val deckPlanes = IntArray(RpgDeck.MAX)
    /** Les lumières de la bande, à la finesse d'une couche du [deck]. */
    private val deckLight = PxLight()
    /** La bande de l'image en cours ([draw]) : la couche du premier plan, sur laquelle viennent ensuite les personnages. */
    private var band: PxScreen? = null

    private fun planOf(look: RpgArt.WorldLook): RpgDeck.Plan =
        plan?.takeIf { planFor === look && it.split == cached } ?: RpgDeck.Plan(look, cached).also { plan = it; planFor = look }

    /** La couche [seg] du plan en cours : une du [deck], ou la bande. */
    private fun on(seg: Int): PxScreen = if (seg in 0 until deck.count) deck.screen(seg) else band!!

    /** Pose [sp] tel quel en ([x], [y]), en pixels de sa couche [seg], au plan de [speed]. */
    private fun place(seg: Int, sp: PxSprite, x: Int, y: Int, speed: Float, flipX: Boolean = false) {
        if (seg !in 0 until deck.count) { put(band!!, sp, x, y, speed, flipX); return }
        val on = deck.screen(seg)
        if (x >= on.w || x + sp.w <= 0) return
        if (!deck.isLive(seg)) { deck.defer(seg, sp, x, y, flipX); return }
        on.blit(sp, x, y, flipX = flipX)
        deck.touch(seg, y, y + sp.h)
        if (marking && !deck.cached) mark(on, deck.depth(seg), sp, x, y, depthOf(speed).toByte(), flipX)
    }

    /**
     * Où en est un plan du décor montré ([RpgArt.Plane]) : ses groupes posés, de gauche à droite, avec leur début (en
     * pixels du plan), leur rang et leur numéro de passage (qui décale leurs animations).
     */
    private class Run {
        val start = IntArray(RUN_CAP)
        val group = IntArray(RUN_CAP)
        val serial = IntArray(RUN_CAP)
        var count = 0
        var serials = 0

        fun drop() {
            System.arraycopy(start, 1, start, 0, count - 1); System.arraycopy(group, 1, group, 0, count - 1)
            System.arraycopy(serial, 1, serial, 0, count - 1)
            count--
        }

        /** Vrai si le groupe [g] est l'un des [last] derniers posés. */
        fun recent(g: Int, last: Int): Boolean {
            for (j in count - last until count) if (j >= 0 && group[j] == g) return true
            return false
        }
    }

    private var runsFor: RpgArt.WorldLook? = null
    private var runs: Array<Run> = emptyArray()
    /** Le grain des tuiles du décor montré, tiré à chaque décor : les variantes changent d'une partie à l'autre. */
    private var tileSalt = 0

    /** Un nombre au hasard pour la tuile [tile] de la bande [layer], toujours le même tant que le décor reste. */
    private fun tileDice(tile: Int, layer: Int): Int {
        var x = tile * -1640531535 + layer * 668265263 + tileSalt
        x = (x xor (x ushr 15)) * 0x2C1B3C6D
        x = (x xor (x ushr 12)) * 0x297A2D39
        return x xor (x ushr 15)
    }

    /** La variante de la tuile [tile] de la bande [layer] du décor [look] (après [advance]). */
    internal fun tileAt(look: RpgArt.WorldLook, layer: Int, tile: Int): Int {
        val l = look.layers[layer]
        return tileFrame(l, art.layer(look, l.name).frames.size, tile, tileDice(tile, layer))
    }

    /** La variante de la tuile [tile] (voir [RpgArt.Layer.rest]) ; [pick] : son nombre au hasard. */
    private fun tileFrame(layer: RpgArt.Layer, frames: Int, tile: Int, pick: Int): Int {
        val rest = layer.rest
        if (rest <= 0 || frames <= 1) return 0
        val r = (pick ushr 8) and 0xFFFF
        val rare = frames - rest
        if (rare > 0 && Math.floorMod(tile, RARE_EVERY) == 0 && ((pick ushr 24) and 0xFF) < RARE_SHARE) return rest + r % rare
        return r % rest
    }

    /**
     * Fait avancer les plans du décor [look] jusqu'au défilement [scroll], sur une bande de [w] : les groupes sortis à
     * gauche s'en vont, d'autres arrivent à droite, tirés au sort. Entre la fin d'un groupe et le début du `keep`-ième
     * suivant, toute une largeur de bande : jamais plus de `keep` à la fois à l'écran ; et aucun des derniers posés
     * n'est repris, pour ne jamais voir deux fois le même. Un décor changé, ou un saut (retour du caveau) : tirage neuf.
     */
    internal fun advance(look: RpgArt.WorldLook, scroll: Float, w: Int) {
        if (look !== runsFor) { runsFor = look; runs = Array(look.planes.size) { Run() }; tileSalt = dice.nextInt() }
        for (pi in look.planes.indices) {
            val plane = look.planes[pi]; val run = runs[pi]
            val n = plane.groups.size
            if (n == 0) continue
            val u = (scroll * plane.speed).toInt()
            if (run.count > 0 && (u < run.start[0] - w || u > run.start[run.count - 1] + w * 2)) run.count = 0
            val k = minOf(plane.keep, n)
            while (run.count > k && run.start[0] + plane.groups[run.group[0]].width < u) run.drop()
            if (run.count == 0) next(run, plane, k, w, u - dice.nextInt(w.coerceAtLeast(1)))
            while (run.start[run.count - 1] < u + w) next(run, plane, k, w, 0)
        }
    }

    /** Pose le groupe suivant du plan, tiré au sort parmi ceux qui ne sont pas des derniers posés ; [from] : le premier. */
    private fun next(run: Run, plane: RpgArt.Plane, k: Int, w: Int, from: Int) {
        if (run.count == RUN_CAP) run.drop()
        val n = plane.groups.size
        val c = run.count
        val avoid = minOf(k, n - 1, c)
        var pick = dice.nextInt(n - avoid)
        var g = 0
        while (true) {
            if (!run.recent(g, avoid)) { if (pick == 0) break; pick-- }
            g++
        }
        var s = from
        if (c > 0) {
            val last = c - 1
            s = run.start[last] + plane.groups[run.group[last]].width + GAP + dice.nextInt(JITTER + 1)
            if (c >= k) { val j = c - k; s = maxOf(s, run.start[j] + plane.groups[run.group[j]].width + w) }
        }
        run.start[c] = s; run.group[c] = g; run.serial[c] = run.serials++
        run.count = c + 1
    }

    /** Les groupes du plan [plane] à l'écran au défilement [scroll] (après [advance]) : leurs rangs dans [out], leur nombre. */
    internal fun shown(plane: Int, scroll: Float, w: Int, out: IntArray): Int {
        val look = runsFor ?: return 0
        if (plane >= runs.size) return 0
        val run = runs[plane]; val p = look.planes[plane]
        val u = (scroll * p.speed).toInt()
        var n = 0
        for (j in 0 until run.count) {
            if (run.start[j] - u < w && run.start[j] + p.groups[run.group[j]].width - u > 0) out[n++] = run.group[j]
        }
        return n
    }

    /**
     * La lumière à donner aux personnages après [draw] ([PxScreen.light]) : la nuit les assombrit un peu, le jour
     * ne les touche pas. 0 : rien à faire.
     */
    var cast = 0
        private set

    /**
     * Peint le monde [world] sur [w] × [h] pixels, le sol à [ground] ; [scroll] le fait défiler, [time] anime la météo
     * et les feux. Dans les mondes qui suivent le soleil, [kills] (les monstres battus depuis le début de la partie)
     * donne l'heure : le jour baisse peu à peu jusqu'à la nuit, puis remonte par l'aube, en 100 étages. Le temps
     * passe donc en jouant, même en rebouclant le même étage.
     */
    fun draw(s: PxScreen, world: Int, w: Int, h: Int, ground: Int, scroll: Float, time: Float, kills: Long = 0L, special: RpgArt.WorldLook? = null) {
        val look = special ?: RpgArt.WORLDS[world]
        advance(look, scroll, w)
        // Les couches sous la bande : une par suite d'éléments à la même finesse ([RpgDeck.Plan]).
        band = s
        val plan = planOf(look)
        for (i in 0 until plan.decks) deckPlanes[i] = depthOf(plan.speeds[i])
        if (plan.decks > 0) deck.begin(plan, deckPlanes, w, h, keep = cached) else deck.none()
        // Les étoiles d'un ciel à la finesse de la bande se posent sur la couche du fond ([daylight]) : refaite à chaque image.
        if (look.cycle && deck.count > 0 && deck.k(0) == 1) deck.direct(0)
        // Les bandes ont été découpées pour un chemin de douze pixels sous le bord du sol.
        val bottom = ground + 12
        // Au-dessus de la plus haute bande, le ciel continue de la couleur de son premier pixel.
        val sky = if (look.sky != 0) look.sky else art.layer(look, look.layers[0].name).frames[0].px[0]
        // Avec des couches sous la bande, le ciel va sur la plus lointaine ; la bande reste transparente là où rien ne la couvre.
        if (deck.count > 0) { deck.fill(0, sky); s.clear(0) } else s.rect(0, 0, w, h, sky)
        light.clear(); reachCount = 0; soulCount = 0; flyCount = 0
        val dusk = RpgArt.dusk(look)
        // Une image qui peut être assombrie (la nuit, l'orage, un décor sombre) : chaque pixel de la bande note son plan,
        // pour que chaque lumière n'éclaire que ce qui est près d'elle en profondeur. Le ciel est au lointain.
        marking = look.cycle || dusk > 0f || (special == null && world in 1..5)
        if (marking) { if (depth.size < w * h) depth = ByteArray(w * h); java.util.Arrays.fill(depth, 0, w * h, (-1).toByte()) }
        // Les lumières du premier plan : la lanterne, les sorts, l'aura du monstre.
        // Elles éclairent large le long du chemin, mais en profondeur pas plus loin que [FRONT_DEEP].
        for (n in 0 until lampCount) light.add(lamps[n * 4], lamps[n * 4 + 1], lamps[n * 4 + 2], lamps[n * 4 + 3], 0, FRONT_DEEP)
        lampCount = 0
        dayPart = (kills % KILLS_PER_DAY).toFloat() / KILLS_PER_DAY
        dayIndex = kills / KILLS_PER_DAY
        shotSeg = -1
        darkNow = look.cycle && daySun(dayPart)
        starsShown = false
        val printBefore = cloudPrint
        scenery(s, look, w, h, ground, bottom, scroll, time)
        if (!starsShown) nightSky.forget()
        if (cloudPrint == printBefore && !deck.cached) cloudPrint = 0L
        // Les couches gardées reçoivent ce qui y a été noté (ou gardent leurs pixels s'il n'a pas changé).
        deck.finish()
        // La pénombre du décor : elle assombrit tout (le lointain aussi), et les lumières éclairent d'autant plus fort.
        night[0] = 1f - DUSK_RED * dusk; night[1] = 1f - DUSK_GREEN * dusk; night[2] = 1f - DUSK_BLUE * dusk
        light.boost = BOOST * dusk
        // Dans un décor peint sombre, les flammes et les lampes peintes au loin gardent leur clarté.
        glowing = if (dusk > 0f) EMIT_DEPTH else 256
        shone = false
        for (i in 0 until 6) sun[i] = 1f
        val part = (kills % KILLS_PER_DAY).toFloat() / KILLS_PER_DAY
        // La lune d'un décor sans journée : ce que rien n'a recouvert est gardé avant toute lumière, posé après.
        val moonOnly = !look.cycle && shotSeg in 0 until deck.count
        if (moonOnly) nightSky.keep(deck.screen(shotSeg))
        if (look.cycle) daylight(s, w, h, ground, scroll, time, part, sky)
        else if (special == null) storm(s, world, w, h, ground, scroll, time, part)
        // Un décor sombre sans nuit ni orage du moment (une forêt de nuit, un caveau, un cimetière) : sa pénombre seule.
        if (!shone && dusk > 0f) shine(s, w, h, ground)
        if (moonOnly) nightSky.finish(deck.screen(shotSeg))
        if (soulCount > 0) drawSouls(s, time)
        if (flyCount > 0) drawFlies(s)
        band = null
        cast = people()
    }

    private fun ambientColor(r: Float, g: Float, b: Float): Int =
        (0xFF shl 24) or ((r * 255f + .5f).toInt().coerceIn(0, 255) shl 16) or ((g * 255f + .5f).toInt().coerceIn(0, 255) shl 8) or
            (b * 255f + .5f).toInt().coerceIn(0, 255)

    /** L'image a été éclairée par [shine] : [sun] dit la lumière du sol. */
    private var shone = false
    /** Ce que la pénombre du décor laisse de rouge, de vert, de bleu (1 : rien ne change). */
    private val night = floatArrayOf(1f, 1f, 1f)
    /** Le plan à partir duquel une flamme peinte garde sa clarté ([PxLight.apply]) ; 256 : aucune. */
    private var glowing = 256

    /**
     * La lumière des personnages ([cast]) : une part de celle du sol quand la nuit ou l'orage l'assombrissent, et toute
     * la pénombre du décor, pour qu'ils aillent avec lui. 0 : en plein jour, ils gardent leurs couleurs.
     */
    private fun people(): Int {
        val fr = (if (shone) 1f + (sun[3] - 1f) * CAST_SHARE else 1f) * night[0]
        val fg = (if (shone) 1f + (sun[4] - 1f) * CAST_SHARE else 1f) * night[1]
        val fb = (if (shone) 1f + (sun[5] - 1f) * CAST_SHARE else 1f) * night[2]
        // Sur la peau, le bleu de la nuit fait bizarre : les personnages s'assombrissent presque en gris, ils ne
        // gardent qu'une trace de la teinte du décor ([CAST_TINT]).
        val mean = (fr + fg + fb) / 3f
        val r = ((mean + (fr - mean) * CAST_TINT) * 255f).toInt()
        val g = ((mean + (fg - mean) * CAST_TINT) * 255f).toInt()
        val b = ((mean + (fb - mean) * CAST_TINT) * 255f).toInt()
        return if (r >= 255 && g >= 255 && b >= 255) 0 else (r shl 16) or (g shl 8) or b
    }

    /**
     * Le temps qui se gâte, dans les mondes sans soleil : une fois par tour de [KILLS_PER_DAY] monstres, il monte
     * peu à peu, dure, puis retombe. La Forêt a son averse, la Grotte ses lucioles, le Désert sa tempête de sable,
     * la Glace son blizzard, le Volcan son éruption. La lumière baisse d'abord ; ce qui tombe du ciel est posé après,
     * pour rester vif.
     */
    private fun storm(s: PxScreen, world: Int, w: Int, h: Int, ground: Int, scroll: Float, time: Float, part: Float) {
        if (world !in 1..5) return
        // De 0 (rien) à 1 (au plus fort) : une montée et une retombée en douceur.
        val edge = if (part < (STORM_FROM + STORM_TO) / 2f) (part - STORM_FROM) / STORM_RAMP else (STORM_TO - part) / STORM_RAMP
        val k = edge.coerceIn(0f, 1f).let { it * it * (3f - 2f * it) }
        if (k <= 0f) return
        val l = (world - 1) * 6
        // L'éruption rougeoie : sa lumière bat un peu.
        val beat = if (world == 5) k * (.88f + .12f * sin(time * 3f)) else k
        for (i in 0 until 6) sun[i] = 1f + (STORM_LIGHT[l + i] - 1f) * beat
        val scr = scroll.toInt()
        // Ce qui brille dans ce mauvais temps éclaire aussi autour de lui : les lucioles de la Grotte, les bombes de
        // lave du Volcan (aux mêmes endroits que leur dessin, plus bas).
        if (world == 2) for (n in 0 until (k * 18).toInt()) {
            val glow = sin(time * 2f + n * 1.7f)
            if (glow < -.3f) continue
            val x = ((n * 83 + (sin(time * .7f + n) * 10f).toInt() - scr * 3 / 10) % w + w) % w
            val y = ground - 6 - n * 31 % (ground - 10).coerceAtLeast(1) + (sin(time * 1.1f + n * 2f) * 4f).toInt()
            light.add(x, y, if (glow > .4f) 14 else 10, if (n % 3 == 0) FIREFLY_LIME else if (n % 3 == 1) FIREFLY_CYAN else PxLight.FIRE)
        }
        if (world == 5) for (n in 0 until 5) {
            val t = (time * (.3f + n * .04f) + n * .37f) % 1f
            if (t > k) continue
            val from = ((n * 97 + 40 - scr / 8) % w + w) % w
            val x = from + ((t - .5f) * (36f + n * 9f) * (if (n % 2 == 0) 1f else -1f)).toInt()
            light.add(x, ground * 6 / 10 - (sin(t * 3.1416f) * ground * .5f).toInt(), 20, LAVA_LIGHT, 255)
        }
        shine(s, w, h, ground)
        when (world) {
            // L'averse : des traits penchés, et les gouttes qui font des ronds sur le chemin (chacune ailleurs à chaque fois,
            // posée sur le chemin qui défile).
            1 -> {
                // Chaque goutte a sa vitesse et son départ tirés au sort, et retombe ailleurs à chaque chute : pas de
                // grille qui ferait des bandes en biais avec des trous entre elles.
                val span = h + 8
                for (n in 0 until (k * 70).toInt()) {
                    val f = time * (150f + chance(n, 4) * 70f) / span + chance(n, 5)
                    val lap = kotlin.math.floor(f).toInt()
                    val y = ((f - lap) * span).toInt() - 4
                    val x = (((chance(n * 31 + lap, 6) * w).toInt() - y / 3 - scr / 2) % w + w) % w
                    val c = if (n % 3 == 0) PxPal.PALE else PxPal.GREY
                    s.px(x, y, c); s.px(x, y - 1, c); s.px(x + 1, y - 2, c)
                }
                val deep = (h - ground - 4).coerceAtLeast(1)
                for (n in 0 until (k * 12).toInt()) {
                    val f = time / DROP_TIME + chance(n, 3)
                    val lap = kotlin.math.floor(f).toInt(); val u = f - lap
                    val x = ((chance(n * 31 + lap, 1) * w).toInt() - scr % w + w) % w
                    val y = ground + 2 + (chance(n * 31 + lap, 2) * deep).toInt()
                    if (u < .15f) s.px(x, y - 1, PxPal.WHITE)
                    PxVfx.rippleAt(s, x.toFloat(), y.toFloat(), u, RAIN, .45f)
                }
            }
            // Les lucioles : des points qui flottent, s'allument et s'éteignent, avec un halo quand ils brillent.
            2 -> for (n in 0 until (k * 18).toInt()) {
                val glow = sin(time * 2f + n * 1.7f)
                if (glow < -.3f) continue
                val x = ((n * 83 + (sin(time * .7f + n) * 10f).toInt() - scr * 3 / 10) % w + w) % w
                val y = ground - 6 - n * 31 % (ground - 10).coerceAtLeast(1) + (sin(time * 1.1f + n * 2f) * 4f).toInt()
                val c = if (n % 3 == 0) PxPal.LIME else if (n % 3 == 1) PxPal.CYAN else PxPal.CREAM
                s.px(x, y, PxPal.WHITE)
                if (glow > .4f) { s.px(x - 1, y, c); s.px(x + 1, y, c); s.px(x, y - 1, c); s.px(x, y + 1, c) }
            }
            // La tempête de sable : un voile tramé, et des filets de sable qui filent à l'horizontale.
            3 -> {
                if (k > .5f) s.shade(0, 0, w, h, SAND, 1)
                // Comme l'averse : vitesse et hauteur tirées au sort, une autre hauteur à chaque traversée.
                val span = w + 8
                for (n in 0 until (k * 60).toInt()) {
                    val f = time * (200f + chance(n, 7) * 170f) / span + chance(n, 8)
                    val lap = kotlin.math.floor(f).toInt()
                    val x = span - ((f - lap) * span).toInt() - 8
                    val y = ((chance(n * 31 + lap, 9) * h).toInt() + (sin(time * 1.5f + n) * 3f).toInt() + h) % h
                    s.rect(x, y, 3 + n % 4, 1, if (n % 3 == 0) PxPal.CREAM else SAND)
                }
            }
            // Le blizzard : la neige redouble et file en biais, dans un voile blanc.
            4 -> {
                if (k > .6f) s.shade(0, 0, w, ground, PxPal.PALE, 1)
                // Comme l'averse : chaque flocon a ses vitesses, et repart d'ailleurs à chaque chute.
                for (n in 0 until (k * 90).toInt()) {
                    val f = time * (50f + chance(n, 10) * 48f) / h + chance(n, 11)
                    val lap = kotlin.math.floor(f).toInt()
                    val y = ((f - lap) * h).toInt()
                    val x = (((chance(n * 31 + lap, 12) * w).toInt() - (time * (95f + chance(n, 13) * 78f)).toInt()) % w + w) % w
                    s.px(x, y, PxPal.WHITE)
                    if (n % 4 == 0) s.px(x + 1, y, PxPal.WHITE)
                }
            }
            // L'éruption : des bombes de lave montent et retombent au loin, la cendre descend en flocons gris.
            else -> {
                for (n in 0 until 5) {
                    val t = (time * (.3f + n * .04f) + n * .37f) % 1f
                    if (t > k) continue
                    val from = ((n * 97 + 40 - scr / 8) % w + w) % w
                    val x = from + ((t - .5f) * (36f + n * 9f) * (if (n % 2 == 0) 1f else -1f)).toInt()
                    val y = ground * 6 / 10 - (sin(t * 3.1416f) * ground * .5f).toInt()
                    s.rect(x, y, 2, 2, PxPal.ORANGE); s.px(x, y, PxPal.YELLOW)
                    s.px(x, y + 2, PxPal.FLAME); s.px(x + 1, y + 3, PxPal.RED)
                }
                for (n in 0 until (k * 55).toInt()) {
                    val x = ((n * 47 + (sin(time * 1.3f + n) * 4f + time * 6f).toInt() - scr / 5) % w + w) % w
                    val y = (n * 67 + (time * (14f + n % 4 * 5f)).toInt()) % h
                    val c = if (n % 3 == 0) PxPal.GREY else PxPal.STEEL
                    s.px(x, y, c)
                    if (n % 5 == 0) s.px(x + 1, y, c)
                }
            }
        }
    }

    /**
     * Éclaire le décor déjà peint à l'heure [part] de la journée (0 à 1) : chaque ligne prend sa lumière, du haut
     * du ciel à l'horizon, puis la même jusqu'en bas. La nuit, des étoiles percent là où le ciel est resté nu.
     */
    private fun daylight(s: PxScreen, w: Int, h: Int, ground: Int, scroll: Float, time: Float, part: Float, sky: Int) {
        if (!daySun(part)) return
        // Un ciel fin (le grand chêne) : étoiles, lune et étoiles filantes à sa finesse, là où il est resté nu.
        if (shotSeg in 0 until deck.count) {
            val on = deck.screen(shotSeg)
            nightSky.keep(on)
            shine(s, w, h, ground)
            nightSky.finish(on)
            return
        }
        // Le ciel nu : sur la bande, ou sur la plus lointaine des couches qui sont dessous quand elle est à sa finesse.
        val buf = if (deck.count > 0 && deck.k(0) == 1) deck.screen(0).buf else s.buf
        // Les étoiles : repérées avant d'éclairer (le ciel nu a encore sa couleur), posées après.
        var stars = 0
        val count = (sun[6] * STARS).toInt()
        // Elles restent immobiles (ni défilement ni dérive : seuls les nuages passent devant) ; aucune ne s'éteint, une
        // sur quatre change lentement d'éclat (28/11/2026, sa demande).
        // Leurs places : un semis tiré une fois au hasard sur un ciel plus large que l'écran (plus d'alignements ni de
        // symétries), dans le haut du ciel (55 % de la hauteur au-dessus du sol).
        val high = (ground * 55 / 100).coerceAtLeast(1)
        for (n in 0 until count) {
            val x = starField[n * 4]
            if (x >= w) continue
            val y = starField[n * 4 + 1] * high / STAR_ROWS
            val tw = starField[n * 4 + 3]
            val glow = if (tw == 0) starField[n * 4 + 2]
                else ((sin(time * tw * .01f + n * 2.3f) + 1f) * 1.5f).toInt().coerceIn(0, 2)
            if (y < h && buf[y * w + x] == sky) starAt[stars++] = (y * w + x) * 4 + glow
        }
        shine(s, w, h, ground)
        for (n in 0 until stars) buf[starAt[n] shr 2] = when (starAt[n] and 3) { 2 -> PxPal.WHITE; 1 -> STAR_PALE; else -> STAR_DIM }
    }

    /** La lumière de l'heure [part] dans [sun] ; faux en plein jour (rien à changer). */
    private fun daySun(part: Float): Boolean {
        var row = 0
        while (row + 2 * DAY_ROW < DAY.size && part >= DAY[row + DAY_ROW]) row += DAY_ROW
        val k = ((part - DAY[row]) / (DAY[row + DAY_ROW] - DAY[row])).coerceIn(0f, 1f)
        for (i in sun.indices) sun[i] = (DAY[row + 1 + i] + (DAY[row + DAY_ROW + 1 + i] - DAY[row + 1 + i]) * k).coerceIn(0f, 1f)
        return !(sun[0] > .995f && sun[1] > .995f && sun[2] > .995f && sun[3] > .995f && sun[4] > .995f && sun[5] > .995f)
    }

    /**
     * Applique la lumière de [sun] et la pénombre du décor ([night]) au décor déjà peint : chaque ligne prend la sienne,
     * du haut du ciel à l'horizon, puis la même jusqu'en bas. Les couches sous la bande ([deck]) prennent la même, à
     * leur finesse. Les personnages en prennent leur part ensuite ([people]).
     */
    private fun shine(s: PxScreen, w: Int, h: Int, ground: Int) {
        val nr = night[0]; val ng = night[1]; val nb = night[2]
        // Les feux, les bougies et les lanternes rendent leur clarté aux pixels autour d'eux, chacun dans sa profondeur :
        // voir [PxLight].
        light.ambient(sun[0] * nr, sun[1] * ng, sun[2] * nb, sun[3] * nr, sun[4] * ng, sun[5] * nb, ground * 6 / 10)
        light.apply(s, w, h, null, if (marking) depth else null, emissive = glowing)
        // Les couches sous la bande : la même ambiance et les mêmes lumières, à leur finesse, chaque pixel à son plan ;
        // seulement sur les lignes qu'elles ont reçues.
        // L'ambiance, pour les couches que la carte graphique éclaire ([RpgDeck.gpuLit]) : du haut à l'horizon.
        deck.ambientTop = ambientColor(sun[0] * nr, sun[1] * ng, sun[2] * nb)
        deck.ambientLow = ambientColor(sun[3] * nr, sun[4] * ng, sun[5] * nb)
        deck.ambientHorizon = (ground * 6 / 10).coerceAtLeast(1)
        for (i in 0 until deck.count) {
            if (!deck.used(i)) continue
            val on = deck.screen(i); val k = deck.k(i)
            if (deck.cached) {
                if (deck.unlit[i]) continue
                // Aucune lumière n'atteint son plan, pas de flamme peinte à garder claire : la carte graphique l'assombrit.
                if (glowing == 256 && !light.reaches(deck.plane[i])) { deck.gpuLit[i] = true; continue }
                deckLight.scaledFrom(light, k)
                deckLight.ambient(sun[0] * nr, sun[1] * ng, sun[2] * nb, sun[3] * nr, sun[4] * ng, sun[5] * nb, ground * k * 6 / 10)
                deckLight.apply(on, on.w, deck.bottom[i], null, null, deck.plane[i], k, glowing, from = deck.top[i])
                deck.spoil(i)
                continue
            }
            deckLight.scaledFrom(light, k)
            deckLight.ambient(sun[0] * nr, sun[1] * ng, sun[2] * nb, sun[3] * nr, sun[4] * ng, sun[5] * nb, ground * k * 6 / 10)
            deckLight.apply(on, on.w, deck.bottom[i], null, if (marking) deck.depth(i) else null, deck.plane[i], k, glowing, from = deck.top[i])
        }
        shone = true
    }

    /**
     * Les étoiles et la lune notées sur leur couche à elles ([ss], couches gardées) : les mêmes pixels qu'à l'image
     * d'avant, la couche reste telle quelle ; sinon elle est effacée, et ses lignes sont celles des pixels notés.
     */
    private fun starsDrawn(ss: Int, o: PxScreen) {
        starsShown = true
        if (nightSky.same() && deck.intact(ss)) { deck.hold(ss); return }
        deck.direct(ss)
        deck.touch(ss, nightSky.rowsFrom(o.w), nightSky.rowsTo(o.w))
    }

    /** La couche des étoiles : la sienne quand les couches sont gardées ([RpgDeck.Plan.starSeg]), sinon celle du ciel [seg]. */
    private fun starSegOr(plan: RpgDeck.Plan, seg: Int): Int = if (deck.cached && plan.starSeg in 0 until deck.count) plan.starSeg else seg

    /** Les bandes, les éléments posés entre elles, le chemin et la météo, en plein jour. */
    private fun scenery(s: PxScreen, look: RpgArt.WorldLook, w: Int, h: Int, ground: Int, bottom: Int, scroll: Float, time: Float) {
        val plan = planOf(look)
        portalTop = 0; portalFoot = 0
        bandLift = bottom - ground
        for (i in look.layers.indices) {
            props(look, i, w, bottom, scroll, time)
            if (i == plan.portalBefore) drawPortal(plan.portalSeg, w, ground, scroll, time)
            val layer = look.layers[i]
            val seg = plan.layerSeg[i]
            // Sur sa couche, [k] fois plus fine que la bande : son dessin tel quel, son défilement compté [k] fois.
            val on = on(seg)
            val k = layer.grain
            val ridge = layer.ridge
            if (ridge != null) {
                // Des collines ou montagnes calculées ([PxHills]) : tuile après tuile, sans jamais se répéter.
                val m = art.mountains(ridge)
                val tw = com.Atom2Universe.app.games.pixel.PxBand.TILE
                val shift = ((scroll * layer.speed + time * layer.drift) * k).toInt()
                var tile = Math.floorDiv(shift, tw)
                var x = tile * tw - shift
                val y = bottom * k - ridge.height
                while (x < w * k) {
                    m.tile(tile, patient)?.let { place(seg, it.sprite, x, y + it.top, layer.speed) }
                    x += tw; tile++
                }
                // Les suivantes, qui entrent par la droite, se préparent d'avance.
                m.tile(tile); m.tile(tile + 1)
                if (seg in 0 until deck.count && !deck.cached) deck.touch(seg, 0, h * k)
                between(look, i, seg, on, k, w, ground, scroll, time)
                continue
            }
            val a = art.layer(look, layer.name)
            val sp = a.frames[0]
            val shift = ((scroll * layer.speed + time * layer.drift) * k).toInt()
            var tile = Math.floorDiv(shift, sp.w)
            var x = tile * sp.w - shift
            val y = bottom * k - a.base - sp.h
            // Chaque bande note son plan, selon sa vitesse.
            if (layer.rest == 0) {
                while (x < w * k) { place(seg, sp, x, y, layer.speed); x += sp.w }
            } else {
                // Chaque tuile tire sa variante (toujours la même pour la même tuile : rien ne clignote).
                while (x < w * k) {
                    val f = tileFrame(layer, a.frames.size, tile, tileDice(tile, i))
                    place(seg, a.frames[f], x, y, layer.speed)
                    x += sp.w; tile++
                }
            }
            // Ce qui vit entre deux bandes peut monter dans tout le ciel de sa couche.
            if (seg in 0 until deck.count && !deck.cached) deck.touch(seg, 0, h * k)
            // Le ciel fin, la nuit : étoiles et lune notées juste après lui, avant les nuages, posées après la lumière
            // là où rien ne les a recouvertes ([RpgNightSky]). Couches gardées : sur la leur, juste au-dessus du ciel.
            if (i == 0 && darkNow && k > 1 && seg in 0 until deck.count) {
                val ss = starSegOr(plan, seg)
                val o = this.on(ss)
                if (ss == seg) deck.direct(ss)
                nightSky.alone = ss != seg
                nightSky.begin(o, k, w, ground, minOf(o.h, ground * k), time, dayPart, dayIndex, sun[6], starField, STAR_ROWS)
                if (ss != seg) starsDrawn(ss, o)
                shotSeg = ss
            }
            // Un décor toujours de nuit, sans journée ([RpgArt.LiveSky.moon]) : sa lune seule, qui fait sa course sur
            // toute la journée ; posée à la fin de l'image ([moonOnly]).
            if (i == 0 && !look.cycle && k > 1 && seg in 0 until deck.count && look.skin?.let { RpgArt.LIVE_SKIES[it] }?.moon == true) {
                val ss = starSegOr(plan, seg)
                val o = this.on(ss)
                if (ss == seg) deck.direct(ss)
                nightSky.alone = ss != seg
                nightSky.begin(o, k, w, ground, minOf(o.h, ground * k), time, dayPart, dayIndex, 0f, starField, STAR_ROWS, whole = true)
                if (ss != seg) starsDrawn(ss, o)
                shotSeg = ss
            }
            between(look, i, seg, on, k, w, ground, scroll, time)
        }
        props(look, look.layers.size, w, bottom, scroll, time)
        if (plan.portalBefore == look.layers.size) drawPortal(plan.portalSeg, w, ground, scroll, time)
        look.path?.let { c ->
            val seg = plan.pathSeg
            val p = on(seg)
            if (seg in 0 until deck.count) { deck.direct(seg); deck.touch(seg, ground, h) }
            p.rect(0, ground, w, h - ground, c[0])
            // Le chemin est le premier plan.
            if (p === s && marking && ground < h) java.util.Arrays.fill(depth, maxOf(0, ground) * w, h * w, 0)
            p.rect(0, ground, w, 1, c[2])
            p.rect(0, h - 3, w, 3, c[1])
            val g = scroll.toInt()
            for (k in 0 until 22) {
                val x = ((k * 53 + 11 - g) % w + w) % w
                p.rect(x, ground + 3 + k * 5 % 7, 2, 1, c[1])
            }
            // Le tout premier plan : ce qui est posé devant le chemin, au bas de l'image.
            props(look, look.layers.size + 1, w, bottom, scroll, time)
        }
        when (look.weather) {
            RpgArt.SNOW -> for (k in 0 until 30) {
                val x = ((k * 37 + time * (6f + k % 3 * 5f) + scroll * .2f).toInt() % w + w) % w
                val y = (k * 53 + (time * (12f + k % 5 * 4f)).toInt()) % ground
                s.px(w - 1 - x, y, PxPal.WHITE)
            }
            // La brume du cimetière : des nappes qui roulent au ras du sol, entre les tombes et jusque sur le chemin, avec
            // des trouées ; des feux follets y flottent.
            // Ailleurs qu'au cimetière (la Forêt hantée), rien n'est au plan des tombes : elle défile au pas du chemin.
            RpgArt.MIST -> {
                PxVfx.fog(s, 0, ground - FOG_HIGH, w, FOG_HIGH + FOG_LOW, time, if (look === RpgArt.GRAVEYARD) scroll * FOG_SPEED else scroll)
                placeSouls(w, ground, scroll, time)
            }
            // La forêt des critters : une brume bleue plus légère au ras du sol, et ses lucioles. Elle couvre le chemin et
            // rien d'autre : elle défile à son pas (26/11 ; au plan des tombes du cimetière, elle glissait sur lui).
            RpgArt.FIREFLIES -> {
                PxVfx.fog(s, 0, ground - FOG_HIGH / 2, w, FOG_HIGH / 2 + FOG_LOW, time, scroll, PxRamps.ICE, .45f)
                placeFlies(w, ground, scroll, time)
            }
            RpgArt.EMBERS -> for (k in 0 until 18) {
                val x = ((k * 41 - scroll * .3f + sin(time * 2f + k) * 3f).toInt() % w + w) % w
                val y = ground - 1 - (k * 29 + (time * (9f + k % 4 * 5f)).toInt()) % ground
                s.px(x, y, if (k % 3 == 0) PxPal.YELLOW else PxPal.ORANGE)
            }
        }
        // Sous l'eau, des bulles montent du fond, devant le décor (les lointaines sont posées entre ses bandes : [between]).
        if (look.skin == "fonds_marins" || look.skin == "epaves")
            PxVfx.bubbleField(s, 0, 0, w, ground + 3, time, scroll, PxRamps.ICE, count = 7, rise = .8f)
    }

    /**
     * Ce qui vit entre deux bandes d'un décor, posé sur [on] juste après la bande [i] ([k] : la finesse de sa couche) :
     * deux traces d'oscilloscope au néon dans le ciel de la ville, derrière ses tours ; les bulles lointaines des fonds
     * marins, derrière les rochers.
     */
    /**
     * Le portail d'un étage bonus ([portal]), sur sa couche [seg] (deux fois plus fine que la bande, son dessin intact) :
     * il entre par la droite et sort à gauche au fil de la marche, posé au loin derrière le chemin.
     */
    private fun drawPortal(seg: Int, w: Int, ground: Int, scroll: Float, time: Float) {
        portalOut = false
        if (portal < 0f || portalFrom.isNaN() || seg !in 0 until deck.count) return
        val a = art.portal(portalKind)
        val sp = a.frames[(time * PORTAL_FPS).toInt() % a.frames.size]
        val k = RpgDeck.PORTAL_GRAIN
        val half = (sp.w + k - 1) / k / 2 + 2
        // Il entre par la droite et défile exactement au pas de son plan, compté comme les bandes ([scenery]) : en pixels
        // de sa couche, arrondis de la même façon.
        val s = RpgDeck.PORTAL_SPEED * k
        val x = (w + half) * k - ((scroll * s).toInt() - (portalFrom * s).toInt())
        val mid = x / k
        if (mid < -half) { portalOut = true; return }
        // Ses pieds juste sous le haut du chemin : cachés derrière ce qui est plus près, il se tient au loin.
        val foot = ground + PORTAL_SINK
        place(seg, sp, x - sp.w / 2, foot * k - sp.h + portalSink(portalKind, a), RpgDeck.PORTAL_SPEED)
        portalMid = mid; portalFoot = foot; portalTop = foot - (sp.h - portalSink(portalKind, a) + k - 1) / k
        // Un portail à la façon d'une porte des étoiles : il fait de la lumière, à la couleur de son tourbillon, et se voit
        // de loin la nuit (sa demande du 28/11/2026 : il était sombre dans la Prairie de nuit). En plein jour, rien ne change.
        val tall = foot - portalTop
        val beat = 1f + .08f * sin(time * PORTAL_PULSE)
        light.add(mid, foot - tall / 2, (tall * PORTAL_GLOW * beat).roundToInt(), portalLight(portalKind, a),
            depthOf(RpgDeck.PORTAL_SPEED))
    }

    /** Les lignes vides sous le dessin de chaque portail (toutes ses images), comptées une fois. */
    private val portalSinks = IntArray(3) { -1 }
    private fun portalSink(kind: Int, a: PxAnim): Int {
        val i = kind.coerceIn(0, portalSinks.size - 1)
        if (portalSinks[i] >= 0) return portalSinks[i]
        var low = 0
        for (f in a.frames) for (y in f.h - 1 downTo 0) {
            if ((0 until f.w).any { f.px[y * f.w + it] ushr 24 != 0 }) { if (y > low) low = y; break }
        }
        val h = a.frames[0].h
        return (h - 1 - low).coerceAtLeast(0).also { portalSinks[i] = it }
    }

    /** La couleur de la lumière de chaque portail : la moyenne des pixels vifs et colorés de son dessin, comptée une fois. */
    private val portalTones = IntArray(3)
    private fun portalLight(kind: Int, a: PxAnim): Int {
        val i = kind.coerceIn(0, portalTones.size - 1)
        if (portalTones[i] != 0) return portalTones[i]
        var r = 0L; var g = 0L; var b = 0L; var n = 0
        for (f in a.frames) for (c in f.px) {
            if (c ushr 24 == 0) continue
            val cr = c shr 16 and 255; val cg = c shr 8 and 255; val cb = c and 255
            val hi = maxOf(cr, cg, cb); val lo = minOf(cr, cg, cb)
            if (hi < 170 || hi - lo < 70) continue
            r += cr; g += cg; b += cb; n++
        }
        if (n == 0) return PxLight.FIRE.also { portalTones[i] = it }
        // Poussée vers le plus clair, pour qu'elle éclaire franchement.
        val m = maxOf(r, g, b).toFloat() / n
        val s = 255f / m
        val tone = ((r / n * s).toInt().coerceAtMost(255) shl 16) or ((g / n * s).toInt().coerceAtMost(255) shl 8) or (b / n * s).toInt().coerceAtMost(255)
        return tone.also { portalTones[i] = it }
    }

    private fun between(look: RpgArt.WorldLook, i: Int, seg: Int, layerOn: PxScreen, k: Int, w: Int, ground: Int, scroll: Float, time: Float) {
        var on = layerOn
        // Couches gardées : ce qui se dessine ici change à chaque image, sur une couche refaite à chaque image.
        val kept = deck.cached && seg in 0 until deck.count
        // Un ciel vivant ([RpgArt.LiveSky]) : ses nuages cotonneux, calculés en direct, juste après sa bande `after`.
        look.skin?.let { RpgArt.LIVE_SKIES[it] }?.let { sky ->
            if (sky.clouds && i == sky.after) {
                val cs = planOf(look).cloudSeg
                val target = if (kept && cs in 0 until deck.count) cs else seg
                if (kept) on = this.on(target)
                val sk = clouds ?: PxClouds(look.skin.hashCode() xor com.Atom2Universe.app.games.pixel.PxBand.RUN).also { clouds = it }
                // Posés juste après des collines de sable ([RpgArt.HILLS]) : leurs pics déforment un peu les nuages qui
                // passent devant ([PxClouds.terrain]).
                val layer = look.layers[i]
                val hills = layer.ridge as? PxHills.Plane
                if (hills != null) {
                    reliefBand = art.mountains(hills) as PxHills
                    reliefGrain = hills.grain.toFloat()
                    reliefShift = scroll * layer.speed
                    sk.terrain = relief
                } else sk.terrain = null
                sk.later = kept
                sk.draw(on, k, w, ground, scroll * CLOUD_SPEED, time, if (look.cycle) dayPart else Float.NaN)
                if (kept) {
                    // Les mêmes nuages aux mêmes places qu'à l'image d'avant : la couche reste telle quelle.
                    if (sk.print == cloudPrint && deck.intact(target)) deck.hold(target)
                    else { deck.direct(target); sk.blitAll(on); deck.touch(target, sk.drawnTop, sk.drawnBottom) }
                    cloudPrint = sk.print
                }
            }
        }
        if (kept && look.skin in BETWEEN_SKINS) { deck.direct(seg); deck.touch(seg, 0, on.h) }
        when (look.skin) {
            "ville_neon" -> if (i == 0) {
                PxVfx.scope(on, 0, ground * k * 16 / 100, w * k, 3.5f * k, time, PxVfx.NEON, PxVfx.WAVE_SINE, 2.2f, .3f)
                PxVfx.scope(on, 0, ground * k * 27 / 100, w * k, 2.5f * k, time * .8f + 3f, PxRamps.TEAL, PxVfx.WAVE_HEART, 1.6f, .25f)
            }
            "fonds_marins", "epaves" -> if (i == 1)
                PxVfx.bubbleField(on, 0, 0, w * k, (ground + 4) * k, time, scroll * .1f * k, PxRamps.ICE, count = 9, size = k * .5f, rise = .55f, seed = 77)
        }
    }

    /** Les collines derrière les nuages ([between]) et leur défilement, en pixels du jeu. */
    private var reliefBand: PxHills? = null
    private var reliefGrain = 4f
    private var reliefShift = 0f
    /** Leur hauteur au-dessus du chemin à l'abscisse donnée de l'écran, en pixels du jeu (très bas tant qu'elles se versent). */
    private val relief: (Float) -> Float = { x ->
        val z = reliefBand?.heightAt((x + reliefShift) * reliefGrain) ?: Float.NaN
        if (z.isNaN()) -1000f else z / reliefGrain - bandLift
    }
    /** De combien le bas des bandes passe sous la ligne du chemin, en pixels du jeu ([scenery]). */
    private var bandLift = 12

    /** L'empreinte des nuages posés à l'image d'avant ([PxClouds.print]). */
    private var cloudPrint = 0L
    /** Les étoiles ont été notées sur leur couche à cette image ([starsDrawn]) ; sinon leur image d'avant est oubliée. */
    private var starsShown = false

    /** Les nuages calculés en direct du décor qui en a ([between]) : faits à sa première image. */
    private var clouds: PxClouds? = null
    /** Le moment de la journée de l'image en cours (0 à 1, voir [DAY]), pour la couleur des nuages ; [dayIndex] : quelle journée. */
    private var dayPart = 0f
    private var dayIndex = 0L
    /**
     * Le ciel de nuit d'un décor dont le ciel est une couche fine ([RpgNightSky]) : ses étoiles et sa lune, notées sur la
     * couche [shotSeg] juste après le dessin du ciel (-1 : pas cette image), posées après la lumière.
     */
    private val nightSky = RpgNightSky()
    private var shotSeg = -1
    /** Cette image n'est pas en plein jour (un décor qui a sa journée) : la nuit s'y prépare. */
    private var darkNow = false

    /**
     * Les feux follets du cimetière : quelques flammes pâles qui flottent entre les tombes (elles défilent avec elles),
     * dérivent, montent et descendent, s'allument et s'éteignent chacune à son rythme, ailleurs à chaque fois. Chacune
     * éclaire les tombes autour d'elle ; elles se dessinent après la lumière, pour garder leur clarté ([drawSouls]).
     */
    private fun placeSouls(w: Int, ground: Int, scroll: Float, time: Float) {
        soulCount = 0
        val wrap = w + 60f
        for (k in 0 until SOULS) {
            val f = time / (SOUL_CYCLE + k * 1.3f) + k * .37f
            val lap = kotlin.math.floor(f).toInt(); val u = f - lap
            // Elle s'allume, brille, puis s'éteint ; elle reste éteinte un moment avant de renaître ailleurs.
            val strength = minOf(1f, minOf(u, .85f - u) * 6f)
            if (strength <= 0f) continue
            val at = chance(k * 131 + lap, 11) * wrap
            val x = ((at - scroll * FOG_SPEED + time * (2f + k)) % wrap + wrap) % wrap - 30f + sin(time * .9f + k) * 6f
            val y = ground - 8f - chance(k * 131 + lap, 12) * 14f + sin(time * (1.3f + k * .2f) + k * 2f) * 3f
            val i = soulCount++ * 3
            soulAt[i] = x; soulAt[i + 1] = y; soulAt[i + 2] = strength
            light.add(x.roundToInt(), y.roundToInt(), (SOUL_LIGHT * strength).toInt(), SOUL_COLOR, SOUL_DEPTH)
        }
    }

    /**
     * Les lucioles de la forêt des critters : une vingtaine de points qui flottent à toutes les hauteurs, dérivent un
     * peu plus lentement que le chemin (elles sont entre les arbres), s'allument et s'éteignent chacune à son rythme.
     * Allumées, elles éclairent autour d'elles (vert tendre ou bleu) ; elles se dessinent après la lumière ([drawFlies]).
     */
    private fun placeFlies(w: Int, ground: Int, scroll: Float, time: Float) {
        flyCount = 0
        val wrap = w + 40f
        for (k in 0 until FLIES) {
            val glow = sin(time * (1.1f + k % 5 * .23f) + k * 1.7f)
            if (glow < -.2f) continue
            val strength = ((glow + .2f) / 1.2f).coerceIn(0f, 1f)
            val x = ((k * 97f - scroll * (.45f + k % 3 * .15f) + sin(time * .5f + k) * 12f) % wrap + wrap) % wrap - 20f
            val y = ground - 4f - (k * 37 % (ground - 8).coerceAtLeast(1)) + sin(time * (.8f + k % 4 * .2f) + k * 2f) * 5f
            val i = flyCount++ * 3
            flyAt[i] = x; flyAt[i + 1] = y; flyAt[i + 2] = strength
            if (strength > .35f) light.add(x.roundToInt(), y.roundToInt(), (6 + 8 * strength).toInt(), if (k % 3 == 0) FIREFLY_CYAN else FIREFLY_LIME)
        }
    }

    /** Les lucioles posées par [placeFlies] : un point, et sa petite croix de lumière quand elle brille. */
    private fun drawFlies(s: PxScreen) {
        for (n in 0 until flyCount) {
            val i = n * 3
            val x = flyAt[i].roundToInt(); val y = flyAt[i + 1].roundToInt(); val k = flyAt[i + 2]
            val c = if (n % 3 == 0) PxPal.CYAN else PxPal.LIME
            s.px(x, y, if (k > .6f) PxPal.WHITE else c)
            if (k > .55f) { s.px(x - 1, y, c); s.px(x + 1, y, c); s.px(x, y - 1, c); s.px(x, y + 1, c) }
        }
    }

    private val flyAt = FloatArray(FLIES * 3)
    private var flyCount = 0

    /** Les feux follets posés par [placeSouls], par-dessus la lumière : ils gardent leur clarté dans la nuit. */
    private fun drawSouls(s: PxScreen, time: Float) {
        val ramp = soulTones ?: PxRamps.TEAL
            .also { soulTones = it }
        for (n in 0 until soulCount) {
            val i = n * 3
            PxVfx.soul(s, soulAt[i].roundToInt(), soulAt[i + 1].roundToInt(), time, n * 7, ramp, soulAt[i + 2])
        }
    }

    /** Les feux follets de l'image en cours (x, y, force), et leurs tons (ramenés à la variante « vieille console » s'il le faut). */
    private val soulAt = FloatArray(SOULS * 3)
    private var soulCount = 0
    private var soulTones: IntArray? = null

    /** Les éléments à dessiner juste avant la bande [index] : l'arbre de la Prairie, les cristaux de la Grotte. */
    private fun props(look: RpgArt.WorldLook, index: Int, w: Int, bottom: Int, scroll: Float, time: Float) {
        val plan = planOf(look)
        // Du plus loin au plus près ([RpgDeck.Plan.order]) : les éléments à leur place et les plans tirés au sort mêlés.
        val order = plan.order[index]; val orderSeg = plan.orderSeg[index]
        for (oi in order.indices) {
            val code = order[oi]; val seg = orderSeg[oi]
            if (code < 0) { if (runsFor === look) planeAt(look, RpgDeck.Plan.planeOf(code), RpgDeck.Plan.grainOf(code), seg, index, w, bottom, scroll, time); continue }
            val p = look.props[code]
            val tr = p.train
            if (tr != null) { train(look, p, tr, seg, w, bottom, time); continue }
            for (j in p.at.indices) {
                val a = art.prop(look, p, j)
                val sp = if (p.fps > 0f) a.at(time + j * .37f, p.fps) else a.frames[0]
                if (p.fly > 0f) { flyer(seg, p, j, a, sp, w, bottom, (scroll * p.speed).toInt(), time); continue }
                // Sur sa couche, [k] fois plus fine que la bande : ses positions et son défilement y comptent [k] fois.
                val k = p.grain
                val on = on(seg)
                val period = p.period * k
                val g = (scroll * p.speed * k).toInt()
                var x = ((p.at[j] * k - g) % period + period) % period - p.margin * k
                while (x < w * k) {
                    val y = (bottom - p.lift) * k - a.base - sp.h
                    if (p.glow != 0) {
                        if (seg in 0 until deck.count) deck.direct(seg)
                        // La lumière d'une flamme : un halo tramé, plus dense au centre, qui vacille un peu.
                        val cx = x + sp.w / 2; val cy = y + 5 * k
                        val r = (11 + (a.frames.indexOf(sp) % 2)) * k
                        for (dy in -r..r) for (dx in -r..r) {
                            val d = dx * dx + dy * dy
                            if (d <= r * r / 4) { if ((dx + dy) and 1 == 0) on.px(cx + dx, cy + dy, p.glow) }
                            else if (d <= r * r && (dx and 1) == 0 && (dy and 1) == 0) on.px(cx + dx, cy + dy, p.glow)
                        }
                        if (seg in 0 until deck.count) deck.touch(seg, cy - r, cy + r + 1)
                    }
                    // Ce qu'il éclaire quand il fait sombre : la flamme d'une bougie est en haut du dessin, un feu en son milieu.
                    emit(p, a, sp, x, y, p.speed, k, w, on, time, p.at[j] * 31 + j, seg)
                    place(seg, sp, x, y, p.speed); x += period
                }
            }
        }
    }

    /**
     * Le plan tiré au sort [pi] : chaque groupe à sa place du moment, ses éléments de finesse [grain] qui se dessinent
     * avant la bande [index], sur la couche [seg].
     */
    private fun planeAt(look: RpgArt.WorldLook, pi: Int, grain: Int, seg: Int, index: Int, w: Int, bottom: Int, scroll: Float, time: Float) {
        val plane = look.planes[pi]; val run = runs[pi]
        val u = scroll * plane.speed
        val ui = u.toInt()
        val uk = (u * grain).toInt()
        for (j in 0 until run.count) {
            val gr = plane.groups[run.group[j]]
            // Un feu hors de l'écran éclaire encore jusqu'à son rayon : on le garde tant que sa lumière y arrive.
            var glowPad = 0
            for (m in gr.props.indices) glowPad = maxOf(glowPad, look.props[gr.props[m]].light + 1)
            if (run.start[j] - ui >= w + glowPad || run.start[j] + gr.width - ui <= -glowPad) continue
            for (m in gr.props.indices) {
                val p = look.props[gr.props[m]]
                if (p.before != index || p.grain != grain) continue
                val a = art.prop(look, p, 0)
                val sp = if (p.fps > 0f) a.at(time + (run.serial[j] * 3 + m) * .37f, p.fps) else a.frames[0]
                val bx = (run.start[j] + gr.dx[m]) * grain - uk
                val y = (bottom - p.lift) * grain - a.base - sp.h
                emit(p, a, sp, bx, y, plane.speed, grain, w, on(seg), time, run.serial[j] * 7 + m, seg)
                place(seg, sp, bx, y, plane.speed)
            }
        }
    }

    /**
     * Une bête qui vole ([RpgArt.Prop.fly]) : elle traverse la bande dans son sens, à une allure qui varie doucement
     * (sans jamais reculer), en montant et descendant au hasard (deux ondes lentes et un léger battement). Chacune tire
     * de sa place son sens, sa vitesse et ses rythmes. Les dessins regardent à gauche : qui va à droite est retournée.
     */
    private fun flyer(seg: Int, p: RpgArt.Prop, k: Int, a: PxAnim, sp: PxSprite, w: Int, bottom: Int, g: Int, time: Float) {
        val seed = p.at[k] * 31 + k * 977 + p.period
        val right = chance(seed, 0) < .5f
        val speed = p.fly * (.75f + .5f * chance(seed, 1))
        val pace = .3f + .4f * chance(seed, 2)
        val travel = speed * (time + .35f / pace * sin(pace * time + 6.28f * chance(seed, 3)))
        val span = p.period.toFloat()
        val along = p.at[k] + (if (right) travel % span else -(travel % span)) - g
        var x = ((along % span + span) % span).toInt() - p.margin
        val up = p.bob * (.65f * sin(time * (.45f + .5f * chance(seed, 4)) + 6.28f * chance(seed, 5)) +
            .35f * sin(time * (1.2f + .8f * chance(seed, 6)) + 6.28f * chance(seed, 7))) +
            minOf(1.5f, p.bob * .25f) * sin(time * (5f + 2f * chance(seed, 8)))
        // Sur sa couche, [RpgArt.Prop.grain] fois plus fine que la bande.
        val n = p.grain
        val y = (bottom - p.lift - up.roundToInt()) * n - a.base - sp.h
        while (x < w) { place(seg, sp, x * n, y, p.speed, right); x += p.period }
    }

    /**
     * Le train de la locomotive [p] ([RpgArt.Train]), sur la couche [seg]. Chaque passage a sa place dans le temps : la
     * traversée du plus long train possible, puis la pause ; son numéro tire le nombre de wagons, leur ordre et le sens.
     * Les dessins regardent à gauche : le train qui va à droite est retourné, sa locomotive toujours devant. Un pixel de
     * la bande entre deux voitures (les attelages).
     */
    private fun train(look: RpgArt.WorldLook, p: RpgArt.Prop, t: RpgArt.Train, seg: Int, w: Int, bottom: Int, time: Float) {
        val k = p.grain
        val loco = art.prop(look, p, 0)
        val head = if (p.fps > 0f) loco.at(time, p.fps) else loco.frames[0]
        var widest = 0
        for (c in t.cars) widest = maxOf(widest, art.prop(look, look.props[c], 0).frames[0].w)
        var lead = 0
        for (c in t.lead) lead += art.prop(look, look.props[c], 0).frames[0].w + k
        val span = w * k
        val speed = t.pace * k
        val slot = (span + head.w + lead + t.max * (widest + k)) / speed + t.pause
        val n = (time / slot).toInt()
        val travel = (time - n * slot) * speed
        // Ce passage-ci : combien de wagons, lesquels, dans quel sens.
        val seed = n * 7919 + 17
        val count = minOf(t.max, t.min + (chance(seed, 0) * (t.max - t.min + 1)).toInt())
        if (trainPicks.size < count) trainPicks = IntArray(count)
        var length = head.w + lead
        var prev = -1
        for (i in 0 until count) {
            var c = minOf(t.cars.size - 1, (chance(seed, 2 + i) * t.cars.size).toInt())
            if (c == prev && t.cars.size > 1) c = (c + 1) % t.cars.size
            prev = c
            trainPicks[i] = t.cars[c]
            length += art.prop(look, look.props[t.cars[c]], 0).frames[0].w + k
        }
        if (travel > span + length) return
        val right = chance(seed, 1) < .5f
        val x = if (right) travel.toInt() - head.w else span - travel.toInt()
        place(seg, head, x, (bottom - p.lift) * k - loco.base - head.h, p.speed, right)
        // Le bord où s'attache la voiture suivante : derrière la locomotive.
        var edge = if (right) x else x + head.w
        for (i in 0 until t.lead.size + count) {
            val q = look.props[if (i < t.lead.size) t.lead[i] else trainPicks[i - t.lead.size]]
            val a = art.prop(look, q, 0); val sp = a.frames[0]
            val cx = if (right) edge - k - sp.w else edge + k
            if (cx < span && cx + sp.w > 0) place(seg, sp, cx, (bottom - q.lift) * k - a.base - sp.h, p.speed, right)
            edge = if (right) cx else cx + sp.w
        }
    }

    /** Les wagons du passage en cours (rangs dans [RpgArt.WorldLook.props]), refaits à chaque image. */
    private var trainPicks = IntArray(16)

    /** Un nombre entre 0 et 1 tiré de [seed] et [n], toujours le même. */
    private fun chance(seed: Int, n: Int): Float {
        var x = seed * 374761393 + n * 668265263
        x = (x xor (x ushr 13)) * 1274126177
        return ((x xor (x ushr 16)) and 0xFFFF) / 65535f
    }
}

/** Le héros hors de la bande : debout dans un paysage, ou seul pour sa fiche. */
object HeroPainter {
    /** Debout, ([x], [ground]) entre ses pieds, sur le sol. */
    fun stand(s: PxScreen, look: RpgArt.HeroLook, x: Int, ground: Int) = look.idle.put(s, look.idle.frames[0], x, ground + 1)

    /** Le héros debout, seul sur fond transparent : pour sa fiche. Un grand dessin (Shaia) a toute la place qu'il lui faut. */
    fun portrait(look: RpgArt.HeroLook): PxSprite = frames(listOf(look.idle))[0][0]

    /**
     * Toutes les images des animations [anims], chacune seule sur fond transparent, les pieds au même endroit, recadrées
     * ensemble sur ce qu'elles montrent toutes : passer de l'une à l'autre ne fait pas sauter le dessin. Plus large que
     * [maxRatio] fois sa hauteur, la case est coupée de part et d'autre de ses pieds (le bout d'une longue épée).
     */
    fun frames(anims: List<PxAnim>, maxRatio: Float = Float.MAX_VALUE, pad: Int = 0, foot: IntArray? = null): List<Array<PxSprite>> {
        var l = 0; var t = 0; var r = 1; var b = 1
        for (a in anims) {
            val f = a.frames[0]
            l = minOf(l, -a.ax); t = minOf(t, -a.ay); r = maxOf(r, f.w - a.ax); b = maxOf(b, f.h - a.ay)
        }
        val w = r - l; val h = b - t
        val s = PxScreen(w, h, h)
        val all = anims.map { a -> Array(a.frames.size) { i -> s.clear(0); a.put(s, a.frames[i], -l, -t); s.buf.copyOf(w * h) } }
        var x0 = w; var y0 = h; var x1 = -1; var y1 = -1
        // La largeur suit la première animation (le repos) : un charme qui s'étale (Shaia) ne double pas la case, il est
        // coupé sur les côtés (sa remarque du 28/11/2026). La hauteur suit toutes les animations.
        for ((a, frames) in all.withIndex()) for (px in frames) for (y in 0 until h) for (x in 0 until w) if (px[y * w + x] ushr 24 != 0) {
            if (a == 0) { if (x < x0) x0 = x; if (x > x1) x1 = x }
            if (y < y0) y0 = y; if (y > y1) y1 = y
        }
        if (x1 < 0) { x0 = 0; y0 = 0; x1 = w - 1; y1 = h - 1 }
        val ch = y1 - y0 + 1
        val most = (ch * maxRatio).toInt()
        if (x1 - x0 + 1 > most) {
            // Centrée sur ses pieds (-l), sans sortir de ce qui est dessiné.
            x0 = (-l - most / 2).coerceIn(x0, x1 + 1 - most); x1 = x0 + most - 1
        }
        // [pad] pixels vides autour (sauf sous les pieds) : la place de ses étincelles. [foot] reçoit où sont ses pieds.
        x0 -= pad; x1 += pad; y0 -= pad
        val cw = x1 - x0 + 1; val oh = y1 - y0 + 1
        foot?.let { it[0] = -l - x0; it[1] = -t - y0 }
        return all.map { frames -> Array(frames.size) { i ->
            val px = frames[i]
            PxSprite(cw, oh, IntArray(cw * oh) {
                val x = x0 + it % cw; val y = y0 + it / cw
                if (x < 0 || y < 0 || x >= w || y >= h) 0 else px[y * w + x]
            })
        } }
    }
}
