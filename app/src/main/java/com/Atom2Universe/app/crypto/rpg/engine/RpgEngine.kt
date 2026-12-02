package com.Atom2Universe.app.crypto.rpg.engine

import kotlin.math.min

/** Ce qui vient de se passer, pour que l'écran l'anime : rempli par [RpgEngine.step], vidé par l'écran. */
class RpgEvents(private val capacity: Int = 64) {
    val kind = IntArray(capacity)
    val value = DoubleArray(capacity)
    val flag = IntArray(capacity)
    var count = 0
        private set

    fun add(k: Int, v: Double = 0.0, f: Int = 0) {
        if (count >= capacity) return
        kind[count] = k; value[count] = v; flag[count] = f; count++
    }

    fun clear() { count = 0 }

    companion object {
        /** Coup du héros : valeur = dégâts, drapeau = [CRIT] ou [TAP]. */
        const val HERO_HIT = 1
        /** Coup du monstre : valeur = dégâts. */
        const val FOE_HIT = 2
        /** Monstre tué : valeur = or gagné. */
        const val KILL = 3
        /** Pièce rangée dans le sac : valeur = son identifiant, drapeau = rareté, plus [BETTER] si elle est meilleure que celle portée. */
        const val LOOT = 4
        /** Pièce démontée d'office : drapeau = rareté. */
        const val SCRAP = 5
        /** Étage suivant : valeur = l'étage, drapeau = 1 si le héros n'était jamais monté si haut. */
        const val FLOOR_UP = 7
        const val HERO_DOWN = 8
        const val SPAWN = 9
        /** La foudre d'une pièce Légendaire : valeur = dégâts. */
        const val STORM = 14
        /** Le héros allait tomber, son pouvoir le relève. */
        const val REVIVED = 15
        /** Les épines renvoient des dégâts au monstre : valeur = dégâts. */
        const val THORNS = 16
        /** Une collection d'objets vient d'être terminée : drapeau = l'emplacement. */
        const val COLLECTED = 18
        /** Un monstre à aura est tombé : drapeau = son aura ([RpgAura]), valeur = ce qu'il laisse en plus (0 pour la dorée : sa pièce suit). */
        const val AURA = 17
        /** Le mimic : drapeau 0, il se montre ; 1, il est battu (valeur = or gagné) ; 2, il s'est refermé avant la fin. */
        const val MIMIC = 19
        /** Une pierre runique est tombée : drapeau = son rang dans [RpgRules.RUNE_LEVELS]. */
        const val RUNE = 20
        /** Un pouvoir vient d'agir : drapeau = son rang dans [RpgPower], valeur = dégâts ou soin (0 pour une esquive). */
        const val POWER = 21
        /** Une boule à paysage est tombée. */
        const val GLOBE = 22
        /** Un parchemin est tombé (du mimic). */
        const val SCROLL = 23
        /** Une découverte ([RpgFinds]) : valeur = le dessin découvert, drapeau = sa sorte ([RpgFindKind]). */
        const val FIND = 24
        /** Un compagnon agit : valeur = dégâts (ou vie rendue par le soigneur), drapeau = son rang dans [RpgPals.ALL]. */
        const val PAL_HIT = 25
        /** Un compagnon rejoint le héros : drapeau = son rang dans [RpgPals.ALL]. */
        const val PAL_JOIN = 26
        /** Un œuf de compagnon est tombé : il s'ouvre à la taverne. */
        const val PAL_EGG = 27
        /** Une autre apparence d'un compagnon : drapeau = le rang du compagnon. */
        const val PAL_SKIN = 28
        /** Une couleur de toucher trouvée : drapeau = son rang dans RpgTapColors. */
        const val TAP_COLOR = 30
        /** Une forme d'effet du toucher trouvée : drapeau = son rang dans RpgTapShapes. */
        const val TAP_SHAPE = 32
        /** Le sort d'un set complet : drapeau = le set ([RpgSets.ALL]), valeur = dégâts, vie rendue ou bouclier. */
        const val SPELL = 31

        const val CRIT = 1
        const val TAP = 2
        /** Sur [LOOT] : la pièce est meilleure que celle portée. */
        const val BETTER = 8
        /** Sur [LOOT] : la pièce sort d'un coffre de l'antre (déjà montrée par sa roulette : la bande ne la fait pas tomber). */
        const val CHEST = 16
    }
}

/**
 * Le jeu lui-même, sans rien d'Android : le héros marche, se bat, ramasse ; le joueur équipe et forge.
 * Une seule file d'exécution : l'écran appelle [step] à chaque image et les actions entre deux images.
 */
class RpgEngine(val state: RpgState) {
    enum class Phase { WALK, FIGHT, WIN, DOWN }
    enum class Forge { REFUSED, SUCCESS, FAILED }

    /** Les stats du héros, équipement compris. */
    val stats = RpgStats()
    private val probe = RpgStats()
    val events = RpgEvents()

    var phase = Phase.WALK
        private set
    /** Secondes écoulées dans la phase en cours. */
    var phaseTime = 0f
        private set
    var heroHp = 0.0
        private set
    var foe = RpgFoe.SLIME
        private set
    var foeHp = 0.0
        private set
    var foeMaxHp = 1.0
        private set
    private var foeAttack = 0.0
    /** L'aura du monstre qui arrive ou qui se bat (rang dans [RpgAura], 0 : aucune) : tirée dès qu'il se met en marche. */
    var aura = 0
        internal set
    /** Son rang dans le bestiaire, et celui de son dessin quand sa place en a plusieurs ([RpgRules.drawings]). */
    private var beast = 0
    private var drawing = 0
    /**
     * Le tirage du monstre qui arrive, fait à chaque marche : il choisit son dessin ([RpgRules.drawing]) et, pour un
     * boss, ses couleurs (bits 8 et plus). La bande le montre, le bestiaire compte chaque dessin à part.
     */
    var foePick = 0
        private set
    /** Chaque marche a son numéro : le dessin du monstre qui arrive est tiré une fois par marche ([comingLook]). */
    private var walkSerial = 0
    private var lookSerial = -1; private var lookFloor = -1; private var lookWave = -1; private var lookCache = -1
    /** Le monstre en cours est une découverte toute fraîche : la bande écrit « Nouveau ! » au-dessus de lui. */
    private var freshFight = false
    /**
     * Le coffre qui traverse la bande : de 0 (il entre) à 1 (il sort), négatif quand il n'y en a pas. C'est à
     * l'écran de le montrer et de dire quand le joueur le touche ([catchChest]).
     */
    var chest = -1f
        private set
    private var caught = false
    /**
     * Le portail d'un étage bonus, au loin dans le décor ([RpgRules.BONUS_ANY_FIGHT]) : de 0 (il entre) à 1 (il sort),
     * négatif quand il n'y en a pas. Il n'avance que pendant la marche, comme le décor. C'est à l'écran de le montrer et
     * de dire quand le joueur le touche ([enterPortal]).
     */
    var portal = -1f
        private set
    /** L'étage bonus qu'il ouvre : [RpgTally.YARD], [RpgTally.WOODS] ou [RpgTally.CAMP]. */
    var portalKind = RpgTally.YARD
        private set
    /** Touché pendant un combat : l'étage bonus s'ouvre dès ce combat fini. */
    private var portalTaken = false
    /**
     * Le portail est passé sans être touché : il repasse après [RpgRules.PORTAL_BACK] marches (compte à rebours en
     * marches, négatif quand aucun retour n'attend). Le joueur d'un jeu idle ne regarde pas toujours la bande.
     */
    private var portalBack = -1f
    /** Vrai pendant le combat contre le mimic : il remplace le monstre en cours, qui revient ensuite. */
    var mimic = false
        private set
    private var keptAura = 0
    private var strikeCooldown = 0f
    /** Secondes avant le prochain coup du monstre : son animation d'attaque commence avant que le coup porte. */
    var foeCooldown = 0f
        private set
    private var tapCooldown = 0f
    /** Secondes depuis le dernier coup porté par le héros, par le monstre : pour les animations. */
    var sinceStrike = 9f
        private set
    var sinceFoeStrike = 9f
        private set
    /** Ce qu'il reste du bouclier du pouvoir [RpgPower.BARRIER] : il encaisse avant la vie. */
    var barrier = 0.0
        private set
    private var revived = false
    private var stormCooldown = 0f
    /** Avant le prochain sort de chaque set ([RpgSets.ALL]). */
    private val spellCooldown = FloatArray(RpgSets.ALL.size)
    /** Face à un boss ou au mimic, le pouvoir [RpgPower.SLAYER] : par combien il multiplie tous les coups de l'équipe (1 sinon). */
    private var slay = 1.0
    /** Le monstre brûle ([RpgPower.BURN]) depuis le premier coup reçu. */
    private var burning = false
    private var burnCooldown = 0f
    /** Les dégâts en trop du dernier coup fatal, à passer au monstre suivant ([RpgPower.OVERKILL]). */
    private var carry = 0.0
    /** Le prochain monstre ordinaire arrivera à moitié mort ([RpgPower.HARVEST]). */
    private var harvest = false
    /** Avant la prochaine action de chaque compagnon, dans l'ordre de [RpgPals.ALL]. */
    private val palCooldown = FloatArray(RpgPals.ALL.size)
    /** Secondes depuis la dernière action de chaque compagnon : pour son geste. */
    val sincePal = FloatArray(RpgPals.ALL.size) { 9f }

    /** À rappeler après tout changement d'équipement ou de niveau. */
    fun refresh() {
        RpgRules.stats(state, stats)
        if (heroHp > stats.hp) heroHp = stats.hp
        face()
    }

    /** Règle le combat en cours sur le monstre (un boss ?) : à chaque monstre, et dès que l'équipement change. */
    private fun face() {
        slay = if (mimic || foe.boss) 1.0 + stats.power(RpgPower.SLAYER) else 1.0
    }

    private fun enter(p: Phase) {
        phase = p; phaseTime = 0f
        if (p == Phase.WALK) { foePick = kotlin.random.Random.nextInt(1 shl 20); walkSerial++; freshFight = false }
    }

    /**
     * Le dessin ([RpgFinds.look]) du monstre qui arrive ou qui se bat, s'il vient des mondes (-1 : zombies, critters,
     * horde, mimic). Il est tiré parmi les dessins découverts ([RpgFinds.pool]) ; une découverte qui n'a pas encore
     * paru sur la bande passe avant les autres.
     */
    fun comingLook(): Int {
        val s = state
        if (mimic || s.zombie) return -1
        if (phase != Phase.WALK) return RpgFinds.look(beast, drawing)
        if (lookSerial == walkSerial && lookFloor == s.floor && lookWave == s.wave) return lookCache
        lookSerial = walkSerial; lookFloor = s.floor; lookWave = s.wave
        lookCache = pickLook(s.floor, s.wave, foePick)
        return lookCache
    }

    private fun pickLook(floor: Int, wave: Int, pick: Int): Int {
        val s = state
        val boss = wave >= RpgRules.WAVES
        for (l in s.findFresh) if (RpgFinds.isBoss(l) == boss) return l
        val pool = RpgFinds.pool(s, boss, RpgFinds.placeOf(RpgRules.foeAt(floor, wave).common))
        if (pool.isEmpty()) return RpgFinds.look(if (boss) 4 else 0, 0)
        return pool[Math.floorMod(pick, pool.size)]
    }

    /** Vrai tant que le monstre qui arrive ou qui se bat est une découverte pas encore battue. */
    fun isNewFoe(): Boolean =
        if (phase == Phase.WALK) comingLook().let { it >= 0 && it in state.findFresh } else freshFight

    /** Le bestiaire a révélé la découverte [look]. */
    fun seenFind(look: Int) { state.findNew.remove(look) }

    /**
     * Les rendez-vous du calendrier ([RpgFinds]) : à chaque monstre battu ([kill] : la chance de la fourchette), et à
     * chaque étage gagné (la garantie, rattrapée d'un coup après une longue absence).
     */
    private fun discover(kill: Boolean) {
        val s = state
        for (kind in RpgFindKind.ALL) {
            var guard = 0
            while (guard++ < 64 && RpgFinds.left(s, kind)) {
                val k = s.findDone[kind.ordinal]
                val due = s.maxFloor >= RpgFinds.last(kind, k)
                val lucky = !due && kill && s.floor >= RpgFinds.first(kind, k) && s.random() < RpgFinds.chance(kind)
                if (!due && !lucky) break
                val look = RpgFinds.draw(s, kind)
                if (look < 0) break
                s.findDone[kind.ordinal]++
                // Elle attend de paraître sur la bande ; le bestiaire ne la révélera qu'une fois battue (sa remarque du 27/11).
                s.finds += look; s.findFresh += look
                events.add(RpgEvents.FIND, look.toDouble(), kind.ordinal)
                if (lucky) break
            }
        }
    }

    fun step(dt: Float) {
        phaseTime += dt; sinceStrike += dt; sinceFoeStrike += dt
        for (i in sincePal.indices) sincePal[i] += dt
        state.skinTime += dt
        state.tally.playTime += dt
        if (tapCooldown > 0f) tapCooldown -= dt
        roam(dt)
        if (portal >= 0f && !portalTaken && phase == Phase.WALK) {
            portal += dt / (walkTime() * RpgRules.PORTAL_WALKS)
            if (portal >= 1f) { portal = -1f; portalBack = RpgRules.PORTAL_BACK }
        } else if (portalBack >= 0f && phase == Phase.WALK) {
            portalBack -= dt / walkTime()
            if (portalBack < 0f) portal = 0f
        }
        when (phase) {
            Phase.WALK -> {
                heroHp = min(stats.hp, heroHp + stats.hp * RpgRules.WALK_HEAL * dt / walkTime())
                if (phaseTime >= walkTime()) spawn()
            }
            Phase.FIGHT -> fight(dt)
            Phase.WIN -> if (mimic) { if (phaseTime >= MIMIC_OUT) leave() } else if (phaseTime >= winTime()) {
                advance()
                // Le prochain arrive peut-être avec une aura : jamais un boss.
                aura = if (state.wave >= RpgRules.WAVES) 0 else RpgRules.rollAura(state)
                enter(Phase.WALK)
            }
            Phase.DOWN -> if (phaseTime >= DOWN_TIME) revive()
        }
    }

    /** Le coffre baladeur : il attend son tour, traverse, repart. Touché, le combat commence dès que le héros est debout. */
    private fun roam(dt: Float) {
        if (caught) { if (phase == Phase.WALK || phase == Phase.FIGHT) ambush(); return }
        if (mimic) return
        // L'attente est dans la sauvegarde : quitter et revenir ne fait pas venir le coffre plus vite.
        if (chest < 0f) { state.chestIn -= dt; if (state.chestIn <= 0f) chest = 0f; return }
        chest += dt / RpgRules.MIMIC_CROSS
        if (chest >= 1f) nextChest()
    }

    private fun nextChest() {
        chest = -1f
        state.chestIn = RpgRules.MIMIC_MIN + (RpgRules.MIMIC_MAX - RpgRules.MIMIC_MIN) * state.random().toFloat()
    }

    /** Le joueur touche le coffre qui passe : rend vrai s'il y en avait un. */
    fun catchChest(): Boolean {
        if (chest < 0f || mimic || caught) return false
        nextChest()
        caught = true
        state.tally.mimics++
        return true
    }

    /**
     * Le joueur touche le portail : rend vrai s'il y en avait un. En marche, l'étage bonus s'ouvre tout de suite ; en
     * plein combat, dès ce combat fini.
     */
    fun enterPortal(): Boolean {
        if (portal < 0f || portalTaken || state.zombie) return false
        portalTaken = true
        if (phase == Phase.WALK && !mimic) openPortal()
        return true
    }

    /** L'étage bonus du portail touché commence, à sa première vague. Rend faux si aucun portail n'attendait. */
    private fun openPortal(): Boolean {
        if (!portalTaken) return false
        val s = state
        portalTaken = false; portal = -1f
        if (s.zombie) return false
        s.zombie = true
        s.critter = portalKind == RpgTally.WOODS
        s.horde = portalKind == RpgTally.CAMP
        s.tally.bonusMet[portalKind]++
        s.wave = 1
        refresh()
        return true
    }

    /** Le portail est sorti de la bande sans être touché : il s'en va, et repassera ([RpgRules.PORTAL_BACK]). */
    fun portalLeft() {
        if (portal < 0f || portalTaken) return
        portal = -1f; portalBack = RpgRules.PORTAL_BACK
    }

    private fun dropPortal() { portal = -1f; portalTaken = false; portalBack = -1f }

    /** Le coffre était un mimic : le héros, reposé, l'affronte à la place du monstre en cours. */
    private fun ambush() {
        val s = state
        caught = false; mimic = true
        keptAura = aura; aura = 0
        foe = RpgFoe.BOAR
        foeMaxHp = RpgRules.foeHp(s.floor, RpgRules.WAVES, RpgFoe.KING) * RpgRules.MIMIC_HP
        foeHp = foeMaxHp
        // Ses coups : ceux d'un slime d'avant [RpgRules.COMMON_HP] (les monstres ordinaires frappent désormais moins fort).
        foeAttack = RpgRules.foeAttack(s.floor, 1, RpgFoe.SLIME) * RpgRules.COMMON_HP
        heroHp = stats.hp
        engage(MIMIC_INTRO)
        events.add(RpgEvents.MIMIC, 0.0, 0)
        enter(Phase.FIGHT)
    }

    /** Fin du combat contre le mimic, gagné ou non : le héros reprend son chemin là où il l'avait laissé. */
    private fun leave() {
        mimic = false
        aura = keptAura
        heroHp = stats.hp
        enter(Phase.WALK)
        openPortal()
    }

    private fun lootMimic() {
        val s = state
        foeHp = 0.0
        s.slain[RpgRules.MIMIC]++
        val gold = RpgRules.goldFor(s.floor, RpgFoe.KING) * RpgRules.MIMIC_GOLD * (1.0 + stats.gold)
        s.gold += gold; s.tally.gold += gold
        s.ore += share(RpgRules.MIMIC_ORE * (1.0 + stats.ore) * RpgRules.haul(s.floor)); s.dust += RpgRules.hauled(RpgRules.MIMIC_DUST, s.floor)
        events.add(RpgEvents.MIMIC, gold, 1)
        receive(RpgRules.rollItem(s, s.floor, true, stats.find, catalog = catalog))
        // Le mimic vaut un boss pour les pouvoirs des pièces.
        for (i in 0 until share(stats.power(RpgPower.GREED)).toInt()) receive(RpgRules.rollItem(s, s.floor, true, stats.find, catalog = catalog))
        if (s.random() < RpgRules.RUNE_MIMIC) gainRune(rich = true)
        if (s.random() < RpgRules.SCROLL_MIMIC) gainScroll()
        enter(Phase.WIN)
    }

    /** Un parchemin tombe. */
    private fun gainScroll() {
        state.scrolls++; state.tally.scrolls++
        events.add(RpgEvents.SCROLL, 0.0, 0)
    }

    /** Une pierre runique tombe : elle va avec les autres, l'écran la fait voler vers le sac. */
    private fun gainRune(rich: Boolean) {
        val rune = RpgRules.rollRune(state, rich)
        state.runes[rune]++; state.tally.runes++
        events.add(RpgEvents.RUNE, 0.0, rune)
    }

    /** Le temps laissé au monstre vaincu avant le suivant : un zombie et un boss ont une vraie mort à jouer, plus longue. */
    fun winTime(): Float = if (state.zombie || foe.boss) ZOMBIE_OUT else WIN_TIME

    /** Secondes de marche entre deux monstres : moins avec le pouvoir [RpgPower.HASTE]. */
    fun walkTime(): Float = (RpgRules.WALK_TIME / (1.0 + stats.power(RpgPower.HASTE))).toFloat()

    /** Un pouvoir qui se compte en pièces ou en minerais : chaque tranche de 100 % en donne un à coup sûr, le reste est une chance. */
    private fun share(power: Double): Double {
        if (power <= 0.0) return 0.0
        val sure = Math.floor(power)
        return if (power - sure > 0.0 && state.random() < power - sure) sure + 1.0 else sure
    }

    private fun spawn() {
        val s = state
        foe = RpgRules.foeAt(s.floor, s.wave)
        if (foe.boss) aura = 0
        if (s.zombie) {
            beast = RpgRules.beast(s.floor, s.wave, s.zombie, s.critter, s.horde)
            drawing = RpgRules.drawing(beast, foePick)
            freshFight = false
        } else {
            val look = pickLook(s.floor, s.wave, foePick)
            beast = RpgFinds.beastOf(look); drawing = RpgFinds.drawingOf(look)
            freshFight = look in s.findFresh
        }
        // Plus costaud sous une aura.
        foeMaxHp = RpgRules.foeHp(s.floor, s.wave, foe) * (if (aura != 0) RpgRules.AURA_HP else 1.0) *
            (if (foe.boss && s.zombie) RpgRules.ZOMBIE_BOSS_HP else 1.0)
        foeHp = foeMaxHp
        foeAttack = RpgRules.foeAttack(s.floor, s.wave, foe)
        // Les pouvoirs qui entament le monstre avant le premier coup : jamais plus de la moitié de sa vie.
        if (harvest && !foe.boss) { foeHp = foeMaxHp * 0.5; events.add(RpgEvents.POWER, foeMaxHp * 0.5, RpgPower.HARVEST.ordinal) }
        else if (carry > 0.0) {
            val cut = min(carry, foeMaxHp * 0.5)
            foeHp = foeMaxHp - cut
            events.add(RpgEvents.POWER, cut, RpgPower.OVERKILL.ordinal)
        }
        harvest = false; carry = 0.0
        engage(0f)
        events.add(RpgEvents.SPAWN, 0.0, foe.ordinal)
        enter(Phase.FIGHT)
    }

    /** Le début d'un combat : qui frappe quand. [wait] : secondes où personne ne bouge (le mimic se montre). */
    private fun engage(wait: Float) {
        strikeCooldown = wait + FIRST_STRIKE
        foeCooldown = wait + foe.interval * 0.6f
        barrier = stats.hp * stats.power(RpgPower.BARRIER)
        revived = false
        stormCooldown = wait + STORM_EVERY
        // Un sort part une première fois à mi-chemin : un sort lent agit dès le premier combat court.
        for (n in 0 until stats.spellCount) stats.spells[n].let { spellCooldown[it] = wait + RpgSets.ALL[it].every * 0.5f }
        burning = false; burnCooldown = 1f
        for (i in palCooldown.indices) palCooldown[i] = wait + RpgPals.interval(RpgPals.ALL[i].role) * (0.4f + 0.13f * i)
        face()
    }

    /** Ce qu'il reste du temps d'un combat, de 1 (il commence) à 0 (le héros tombe d'épuisement). */
    fun fightLeft(): Float = if (phase == Phase.FIGHT) (1f - phaseTime / RpgRules.FIGHT_LIMIT).coerceIn(0f, 1f) else 1f

    private fun fight(dt: Float) {
        if (phaseTime >= RpgRules.FIGHT_LIMIT) {
            // Le mimic, lui, se referme : personne ne tombe.
            if (mimic) { events.add(RpgEvents.MIMIC, 0.0, 2); enter(Phase.WIN); return }
            heroHp = 0.0
            down()
            return
        }
        strikeCooldown -= dt
        if (strikeCooldown <= 0f) {
            strikeCooldown += (1.0 / stats.speed).toFloat()
            strike()
            if (phase != Phase.FIGHT) return
            // Pouvoir : un second coup dans la foulée.
            if (stats.has(RpgPower.DOUBLE) && state.random() < stats.power(RpgPower.DOUBLE)) {
                strike()
                if (phase != Phase.FIGHT) return
            }
        }
        // Les compagnons, chacun à son rythme.
        if (state.pals.isNotEmpty()) for (i in palCooldown.indices) {
            val pal = RpgPals.ALL[i]
            // Les bêtes qui apportent autre chose (trouvaille, or, force, lumière) ne frappent pas.
            if (pal.key !in state.pals || pal.perk != RpgPalPerk.NONE) continue
            palCooldown[i] -= dt
            if (palCooldown[i] > 0f) continue
            val every = RpgPals.interval(pal.role)
            palCooldown[i] += every
            sincePal[i] = 0f
            if (pal.role == RpgPalRole.HEAL) {
                val heal = min(stats.hp - heroHp, palHeal())
                heroHp += heal
                events.add(RpgEvents.PAL_HIT, heal, i)
                continue
            }
            val hit = palDps() * every * slay * (0.9 + 0.2 * state.random())
            foeHp -= hit; dealt(hit)
            events.add(RpgEvents.PAL_HIT, hit, i)
            if (foeHp <= 0.0) { kill(); return }
        }
        // Pouvoir : la foudre, à intervalle fixe.
        if (stats.powers[RpgPower.STORM.ordinal] > 0.0) {
            stormCooldown -= dt
            if (stormCooldown <= 0f) {
                stormCooldown += STORM_EVERY
                val bolt = stats.attack * stats.power(RpgPower.STORM) * slay
                foeHp -= bolt; dealt(bolt)
                events.add(RpgEvents.STORM, bolt)
                if (foeHp <= 0.0) { kill(); return }
            }
        }
        // Les sorts des sets complets, chacun à son rythme.
        for (n in 0 until stats.spellCount) {
            val k = stats.spells[n]
            val set = RpgSets.ALL[k]
            spellCooldown[k] -= dt
            if (spellCooldown[k] > 0f) continue
            spellCooldown[k] += set.every
            when (set.spell) {
                RpgSpell.HIT, RpgSpell.DRAIN -> {
                    val hit = stats.attack * set.share * slay
                    if (set.spell == RpgSpell.DRAIN) heroHp = min(stats.hp, heroHp + min(hit, foeHp) * RpgSets.DRAIN_HEAL)
                    foeHp -= hit; dealt(hit)
                    events.add(RpgEvents.SPELL, hit, k)
                    if (foeHp <= 0.0) { kill(); return }
                }
                RpgSpell.HEAL -> {
                    val heal = min(stats.hp - heroHp, stats.hp * set.share)
                    heroHp += heal
                    events.add(RpgEvents.SPELL, heal, k)
                }
                RpgSpell.WARD -> {
                    barrier = kotlin.math.max(barrier, stats.hp * set.share)
                    events.add(RpgEvents.SPELL, stats.hp * set.share, k)
                }
                null -> {}
            }
        }
        // Pouvoir de feu : le monstre brûle, une fois par seconde, dès qu'il a reçu un coup.
        if (burning && stats.has(RpgPower.BURN)) {
            burnCooldown -= dt
            if (burnCooldown <= 0f) {
                burnCooldown += 1f
                val fire = stats.attack * stats.power(RpgPower.BURN) * slay
                foeHp -= fire; dealt(fire)
                events.add(RpgEvents.POWER, fire, RpgPower.BURN.ordinal)
                if (foeHp <= 0.0) { kill(); return }
            }
        }
        // Pouvoir de plante : la vie revient doucement pendant le combat.
        if (stats.has(RpgPower.REGROWTH)) heroHp = min(stats.hp, heroHp + stats.hp * stats.power(RpgPower.REGROWTH) * dt)
        foeCooldown -= dt
        if (foeCooldown <= 0f) {
            // Pouvoir d'eau : le monstre, engourdi, frappe moins souvent.
            foeCooldown += (foe.interval / (1.0 - stats.power(RpgPower.FROST))).toFloat()
            sinceFoeStrike = 0f
            // Pouvoir : le coup est esquivé, il ne se passe rien d'autre.
            if (stats.has(RpgPower.DODGE) && state.random() < stats.power(RpgPower.DODGE)) {
                events.add(RpgEvents.POWER, 0.0, RpgPower.DODGE.ordinal)
                return
            }
            val hit = foeAttack * (0.9 + 0.2 * state.random())
            // La défense du héros, puis le pouvoir de terre.
            val raw = RpgRules.damageTaken(hit, stats.defense, state.floor) * (1.0 - stats.power(RpgPower.STONE))
            // Le bouclier encaisse d'abord.
            val absorbed = min(barrier, raw)
            barrier -= absorbed
            val damage = raw - absorbed
            heroHp -= damage; state.tally.hurt += damage
            events.add(RpgEvents.FOE_HIT, damage)
            if (heroHp <= 0.0) {
                if (stats.has(RpgPower.PHOENIX) && !revived) {
                    revived = true
                    heroHp = stats.hp * stats.power(RpgPower.PHOENIX)
                    events.add(RpgEvents.REVIVED)
                } else {
                    heroHp = 0.0
                    down()
                    return
                }
            }
            if (stats.has(RpgPower.THORNS)) {
                // Les épines piquent à chaque coup reçu, d'une part de l'attaque du héros. Pas d'une part du coup du monstre :
                // depuis que son attaque suit l'endurance du héros, elle grandit plus vite que sa vie et il se tuait tout seul.
                val back = stats.attack * stats.power(RpgPower.THORNS)
                foeHp -= back; state.tally.damage += back
                events.add(RpgEvents.THORNS, back)
                if (foeHp <= 0.0) kill()
            }
        }
    }

    /**
     * Un toucher sur la bande : un coup en plus, tout de suite. Il vaut une part des dégâts du héros, pour aider
     * autant à l'étage 500 qu'au premier, et ne vole pas de vie : il aide, il ne joue pas à la place.
     */
    fun tap() {
        state.tally.taps++
        if (phase != Phase.FIGHT || tapCooldown > 0f || (mimic && phaseTime < MIMIC_INTRO)) return
        tapCooldown = (1.0 / stats.tapRate).toFloat()
        val damage = tapHit() * slay * (0.9 + 0.2 * state.random())
        foeHp -= damage; dealt(damage); state.tally.tapHits++
        events.add(RpgEvents.HERO_HIT, damage, RpgEvents.TAP)
        if (state.random() < RpgRules.TAP_COLOR_CHANCE) tapColorFound()
        if (state.random() < RpgRules.TAP_SHAPE_CHANCE) tapShapeFound()
        if (foeHp <= 0.0) kill()
    }

    /** Une couleur de toucher pas encore trouvée, tirée au sort : trouvée et cochée (rien quand toutes le sont). */
    private fun tapColorFound() {
        val left = (1 until RpgRules.TAP_COLORS).filter { state.tapOwned and (1L shl it) == 0L }
        if (left.isEmpty()) return
        val k = left[state.randomInt(left.size)]
        state.tapOwned = state.tapOwned or (1L shl k)
        state.tapColors = state.tapColors or (1L shl k)
        events.add(RpgEvents.TAP_COLOR, 0.0, k)
    }

    /** Une forme d'effet du toucher pas encore trouvée, tirée au sort : trouvée et choisie tout de suite (rien quand toutes le sont). */
    private fun tapShapeFound() {
        val left = (1 until RpgRules.TAP_SHAPES).filter { state.tapShapesOwned and (1L shl it) == 0L }
        if (left.isEmpty()) return
        val k = left[state.randomInt(left.size)]
        state.tapShapesOwned = state.tapShapesOwned or (1L shl k)
        // Choisie tout de suite, sauf si le joueur a choisi « au hasard » : elle entre alors dans le tirage.
        if (state.tapShape != -1) state.tapShape = k
        events.add(RpgEvents.TAP_SHAPE, 0.0, k)
    }

    /** Ce que vaut un toucher, sans le hasard ni le pouvoir des boss : sa part de l'attaque, ses points, ses pour cent. */
    fun tapHit(): Double = (stats.attack * RpgRules.TAP_SHARE + stats.tapPoints) * (1.0 + stats.tap + stats.power(RpgPower.WARCRY))

    /** Des dégâts d'un seul tenant (un coup, un toucher, un éclair, une brûlure) : pour les stats. */
    private fun dealt(damage: Double) {
        val t = state.tally
        t.damage += damage
        if (damage > t.bestHit) t.bestHit = damage
    }

    /** Le héros tombe : pour les stats, une défaite (face à un boss ou non). */
    private fun down() {
        state.tally.downs++
        if (foe.boss) state.tally.bossDowns++
        events.add(RpgEvents.HERO_DOWN)
        enter(Phase.DOWN)
    }

    /** Un coup du héros, avec son attaque et ses critiques. */
    private fun strike() {
        val own = stats
        val crit = state.random() < own.crit
        var damage = own.attack * (if (crit) own.critDamage else 1.0) * (0.9 + 0.2 * state.random())
        // Pouvoir de foudre : un éclair de plus sur un coup critique.
        if (crit) damage += own.attack * stats.power(RpgPower.SHOCK)
        // Face à un boss, le pouvoir qui les chasse.
        damage *= slay
        if (foeHp < foeMaxHp * EXECUTE_BELOW) damage *= 1.0 + stats.power(RpgPower.EXECUTE)
        if (stats.has(RpgPower.FURY)) damage *= 1.0 + stats.power(RpgPower.FURY) * min(1f, phaseTime / FURY_TIME)
        if (stats.has(RpgPower.BERSERK) && heroHp < stats.hp * BERSERK_BELOW) damage *= 1.0 + stats.power(RpgPower.BERSERK)
        // Le vol de vie ne compte que ce que le coup enlève vraiment au monstre.
        if (own.lifesteal > 0.0) heroHp = min(stats.hp, heroHp + min(damage, foeHp) * own.lifesteal)
        foeHp -= damage; dealt(damage)
        state.tally.strikes++; if (crit) state.tally.crits++
        burning = true
        sinceStrike = 0f
        events.add(RpgEvents.HERO_HIT, damage, if (crit) RpgEvents.CRIT else 0)
        if (foeHp <= 0.0) kill()
    }

    private fun kill() {
        // Pouvoirs : ce que le coup fatal avait en trop passe au suivant ; une vie rendue ; le prochain fauché d'avance.
        carry = if (foeHp < 0.0) -foeHp * stats.power(RpgPower.OVERKILL) else 0.0
        if (stats.has(RpgPower.FEAST)) heroHp = min(stats.hp, heroHp + stats.hp * stats.power(RpgPower.FEAST))
        if (mimic) { carry = 0.0; lootMimic(); return }
        val s = state
        if (stats.has(RpgPower.HARVEST) && s.random() < stats.power(RpgPower.HARVEST)) harvest = true
        foeHp = 0.0
        s.kills++; s.tally.kills++
        if (foe.boss) s.bossKills++
        s.addKills(beast, drawing, 1)
        // Une découverte battue pour la première fois : le bestiaire la révèle maintenant.
        if (!s.zombie && s.findFresh.remove(RpgFinds.look(beast, drawing))) { s.findNew += RpgFinds.look(beast, drawing); freshFight = false }
        val special = aura
        val rich = if (special != 0) RpgRules.AURA_HP else 1.0
        if (special != 0) s.addKills(beast, drawing, 1, aura = true)
        val gold = RpgRules.goldFor(s.floor, foe) * (1.0 + stats.gold) * rich
        s.gold += gold; s.tally.gold += gold
        events.add(RpgEvents.KILL, gold, foe.ordinal)
        when (RpgAura.ALL[special]) {
            RpgAura.ORE -> { val o = share(RpgRules.AURA_ORE * (1.0 + stats.ore) * RpgRules.haul(s.floor)); s.ore += o; events.add(RpgEvents.AURA, o.toDouble(), special) }
            RpgAura.DUST -> { val d = RpgRules.hauled(RpgRules.AURA_DUST, s.floor); s.dust += d; events.add(RpgEvents.AURA, d.toDouble(), special) }
            RpgAura.LOOT -> {
                events.add(RpgEvents.AURA, 0.0, special)
                receive(RpgRules.rollItem(s, s.floor, true, stats.find, rarity = RpgRules.auraRarity(s, stats.find), catalog = catalog))
            }
            RpgAura.NONE -> {}
        }
        // Le minerai des monstres : l'affixe [RpgAffix.ORE] en ajoute.
        s.ore += share((if (foe.boss) RpgRules.BOSS_ORE.toDouble() else RpgRules.ORE_CHANCE) * (1.0 + stats.ore) * RpgRules.haul(s.floor))
        s.ore += share(stats.power(RpgPower.PROSPECT) * RpgRules.haul(s.floor))
        // Le chef d'un étage bonus laisse toujours une pièce, un autre boss une fois sur deux ([RpgRules.BOSS_DROP]).
        val chief = foe.boss && s.zombie
        val horde = s.zombie && s.horde
        val yard = s.zombie && !s.horde && !s.critter
        val woods = s.zombie && s.critter
        // Le camp de la horde vise un set ([RpgRules.hordeSet]) : la pièce du chef toujours, une autre sur deux.
        fun aim(always: Boolean): Int =
            if (horde && (always || s.random() < RpgRules.HORDE_AIM)) RpgRules.hordeSet(s) else -1
        fun bossPiece(): RpgItem = RpgRules.rollItem(s, s.floor, true, stats.find, catalog = catalog, aim = aim(chief))
        // Aucune pièce offerte au début (sa demande du 23/11/2026) : tout le butin vient du tirage.
        if (foe.boss) { if (chief || s.random() < RpgRules.BOSS_DROP) receive(bossPiece()) }
        else if (s.random() < RpgRules.dropChance(stats.find) * (if (horde) RpgRules.ZOMBIE_DROP else 1.0))
            receive(RpgRules.rollItem(s, s.floor, false, stats.find, catalog = catalog, aim = aim(false)))
        if (foe.boss) for (i in 0 until share(stats.power(RpgPower.GREED)).toInt()) receive(bossPiece())
        // Le cimetière donne des pierres runiques (son chef toujours), la forêt des critters de rares parchemins (son
        // chef un peu moins rarement) ; ailleurs, un boss laisse parfois une pierre.
        if (yard) { if (chief || s.random() < RpgRules.YARD_RUNE) gainRune(rich = true) }
        else if (foe.boss && !s.zombie && s.random() < RpgRules.RUNE_BOSS) gainRune(rich = false)
        if (woods && s.random() < (if (chief) RpgRules.WOODS_CHIEF_SCROLL else RpgRules.WOODS_SCROLL)) gainScroll()
        rollGlobe(foe.boss)
        turnSkin()
        discover(kill = true)
        palKill()
        enter(Phase.WIN)
    }

    /**
     * Un monstre battu, pour les compagnons : un boss montre parfois une autre apparence d'un compagnon qu'on a ; puis le
     * rendez-vous du calendrier ([palCheck]).
     */
    private fun palKill() {
        val s = state
        if (foe.boss && !s.zombie && s.random() < RpgPals.SKIN_CHANCE) {
            val left = RpgPals.skinsLeft(s)
            if (left.isNotEmpty()) {
                val skin = left[s.randomInt(left.size)]
                s.palSkins += skin; s.palNew += skin
                events.add(RpgEvents.PAL_SKIN, 0.0, RpgPals.index(RpgPals.ofSkin(skin)!!.key))
            }
        }
        palCheck(kill = true)
    }

    /**
     * Le rendez-vous des compagnons ([RpgPals]) : dû à la fin de sa fourchette, ou par chance à un monstre battu dedans.
     * Il laisse un œuf ([RpgState.eggs], sa demande du 28/11/2026 : dans un jeu idle, on ne regarde pas toujours la
     * bande), qui attend à la taverne d'être ouvert ([hatchEgg]) : là, le joueur voit le compagnon arriver.
     */
    private fun palCheck(kill: Boolean) {
        val s = state
        if (s.palDone >= RpgPals.ALL.size || RpgPals.left(s).size <= s.eggs) return
        val k = s.palDone
        val due = s.maxFloor >= RpgPals.last(k)
        val lucky = !due && kill && !s.zombie && s.floor >= RpgPals.first(k) && s.random() < RpgPals.CHANCE
        if (!due && !lucky) return
        s.palDone++
        s.eggs++
        events.add(RpgEvents.PAL_EGG, 0.0, 0)
    }

    /**
     * À la taverne, un œuf s'ouvre : il donne un compagnon pas encore trouvé, au hasard, dans une de ses apparences, qui
     * rejoint aussitôt le héros. Rend cette apparence, ou "" s'il n'y a pas d'œuf (ou plus personne à trouver).
     */
    fun hatchEgg(): String {
        val s = state
        if (s.eggs <= 0) return ""
        val left = RpgPals.left(s)
        if (left.isEmpty()) { s.eggs = 0; return "" }
        s.eggs--
        val pal = left[s.randomInt(left.size)]
        val skin = pal.skins[s.randomInt(pal.skins.size)]
        join(skin)
        refresh()
        return skin
    }

    /** Le compagnon de l'apparence [skin] rejoint le héros, dans cette apparence ; la taverne le révélera. */
    private fun join(skin: String) {
        val s = state
        val pal = RpgPals.ofSkin(skin) ?: return
        s.pals += pal.key; s.palSkins += skin; s.palWear[pal.key] = skin; s.palNew += skin
        events.add(RpgEvents.PAL_JOIN, 0.0, RpgPals.index(pal.key))
    }

    /** À la taverne : le compagnon [key] prend l'apparence [skin], s'il l'a trouvée. */
    fun wearPal(key: String, skin: String): Boolean {
        val s = state
        if (key !in s.pals || skin !in s.palSkins || RpgPals.ofSkin(skin)?.key != key) return false
        s.palWear[key] = skin
        return true
    }

    /** La taverne a révélé l'apparence [skin]. */
    fun seenPal(skin: String) { state.palNew.remove(skin) }

    /** Très rarement, une boule à paysage, tant qu'il reste des décors à gagner pour elle ([RpgRules.GLOBE_CHANCE]). */
    private fun rollGlobe(boss: Boolean) {
        val s = state
        // Tant que les boules gardées ne suffisent pas pour les décors qui restent.
        if (s.globes >= RpgRules.skinsLeft(s) || s.random() >= if (boss) RpgRules.GLOBE_BOSS else RpgRules.GLOBE_CHANCE) return
        s.globes++
        events.add(RpgEvents.GLOBE, 0.0, 0)
    }

    /** Le roulement des décors : après [RpgState.skinMinutes] minutes, au monstre battu, la bande passe au suivant ([nextSkin]). */
    private fun turnSkin() {
        val s = state
        if (s.skinTime < s.skinMinutes * 60.0) return
        s.skinTime = 0.0
        nextSkin()?.let { s.skinNow = it }
    }

    /** Le décor du roulement qui suit celui de la bande (dans l'ordre de la liste des décors), ou null s'il n'y en a pas d'autre. */
    fun nextSkin(): String? {
        val s = state
        val order = listOf(RpgRules.SKIN_WORLD) + RpgSkins.KEYS
        val turns = order.filter { it in s.skinTurns && (it == RpgRules.SKIN_WORLD || it in s.skins) }
        if (turns.isEmpty() || turns.size == 1 && turns[0] == s.skinNow) return null
        val at = order.indexOf(s.skinNow)
        return turns.firstOrNull { order.indexOf(it) > at } ?: turns.first()
    }

    /** Montre tout de suite le décor [key] (gagné, ou [RpgRules.SKIN_WORLD]) ; le roulement repart de lui. */
    fun showSkin(key: String): Boolean {
        val s = state
        if (key != RpgRules.SKIN_WORLD && key !in s.skins) return false
        s.skinNow = key; s.skinTime = 0.0
        return true
    }

    /** Met le décor [key] dans le roulement, ou l'en retire. */
    fun setSkinTurn(key: String, on: Boolean) {
        val s = state
        if (key != RpgRules.SKIN_WORLD && key !in s.skins) return
        if (on) s.skinTurns += key else s.skinTurns -= key
    }

    /**
     * Secoue une boule à paysage : elle donne un décor pas encore gagné, au hasard, qui entre aussitôt dans le
     * roulement. Rend son rang dans [RpgSkins.KEYS], ou -1 s'il n'y a pas de boule (ou plus rien à gagner).
     */
    fun shakeGlobe(): Int {
        val s = state
        if (s.globes <= 0) return -1
        val left = RpgSkins.KEYS.indices.filter { RpgSkins.KEYS[it] !in s.skins }
        if (left.isEmpty()) return -1
        s.globes--
        val won = left[s.randomInt(left.size)]
        s.skins += RpgSkins.KEYS[won]
        s.skinTurns += RpgSkins.KEYS[won]
        return won
    }

    private fun advance() {
        val s = state
        if (foe.boss && s.zombie) {
            // L'étage de zombies était un bonus : son chef battu, le héros joue l'étage pour de bon, au même numéro.
            s.zombie = false; s.wave = 1
            refresh()
            return
        }
        if (foe.boss) {
            s.floor++; s.wave = 1
            // Plus de tirage d'étage bonus après un boss (sa demande du 24/11/2026) : ils viennent après n'importe
            // quel combat, très rarement ([RpgRules.BONUS_ANY_FIGHT]).
            val record = s.floor > s.maxFloor
            if (record) s.maxFloor = s.floor
            events.add(RpgEvents.FLOOR_UP, s.floor.toDouble(), if (record) 1 else 0)
            if (record) { discover(kill = false); palCheck(kill = false) }
            openPortal()
            return
        }
        if (openPortal()) return
        // Très rarement, un monstre ordinaire battu fait paraître le portail d'un étage bonus, au loin.
        if (!s.zombie && portal < 0f && portalBack < 0f && s.random() < RpgRules.BONUS_ANY_FIGHT) { portal = 0f; portalKind = bonusKind() }
        if (!s.pushing && ++s.farmWaves >= RpgRules.FARM_BEFORE_RETRY) { s.pushing = true; s.farmWaves = 0 }
        s.wave++
        if (s.wave >= RpgRules.WAVES && !s.pushing) s.wave = 1
    }

    /**
     * Lequel des trois étages bonus, à parts égales : cimetière, forêt des critters ou camp de la horde
     * ([RpgRules.CRITTER_SHARE], [RpgRules.HORDE_SHARE]).
     */
    private fun bonusKind(): Int {
        val kind = state.random()
        return when {
            kind < RpgRules.CRITTER_SHARE -> RpgTally.WOODS
            kind < RpgRules.CRITTER_SHARE + RpgRules.HORDE_SHARE -> RpgTally.CAMP
            else -> RpgTally.YARD
        }
    }

    /**
     * Aucune punition : battu par un boss, le héros reste à l'étage ; par un monstre ordinaire, il redescend d'un étage.
     * Un étage bonus en cours est perdu, et la défaite n'en tire pas d'autre (sa demande du 24/11/2026).
     */
    private fun revive() {
        val s = state
        carry = 0.0; harvest = false
        if (mimic) { leave(); return }
        // Tombé devant un monstre à aura : rien ne change, le même monstre revient sans elle.
        if (aura != 0) { aura = 0; heroHp = stats.hp; enter(Phase.WALK); return }
        // Battu par le vrai boss de l'étage (pas le chef des zombies) : son crâne reste rouge tant que l'étage n'est pas passé.
        if (foe.boss && !s.zombie) s.bossLost = s.floor
        if (!foe.boss && s.floor > 1) s.floor--
        s.pushing = false; s.farmWaves = 0; s.wave = 1
        s.zombie = false; s.critter = false; s.horde = false
        heroHp = stats.hp
        enter(Phase.WALK)
    }

    // ── Butin ─────────────────────────────────────────────────────────────────────────────────

    /**
     * Vrai si la pièce a une meilleure note ([RpgRules.note], arrondie comme la fiche la montre) que celle portée à son
     * emplacement, ou si l'emplacement est vide. Jamais une favorite, ni à la place d'une favorite portée : le joueur
     * l'a choisie, elle reste. C'est la même note partout : flèche verte, « Auto », tri du sac, sac plein (27/11/2026).
     */
    fun isBetter(item: RpgItem): Boolean {
        if (item.favorite) return false
        val worn = state.equipped[item.slot.ordinal] ?: return true
        return !worn.favorite && RpgRules.shownNote(item) > RpgRules.shownNote(worn)
    }

    /**
     * La note de [item] si des pierres runiques la montaient au plus haut niveau possible ([RpgRules.runeCap]), ses
     * affixes tels qu'ils sont (le tri « Par potentiel » du sac).
     */
    fun potential(item: RpgItem): Double = RpgRules.note(item, maxOf(item.level, RpgRules.runeCap(state)))

    /** La note de l'équipement : la somme de celles des pièces portées (en tête de la fiche du héros). */
    fun gearNote(): Double = state.equipped.sumOf { if (it == null) 0.0 else RpgRules.note(it) }

    /** Les stats du héros s'il portait [item] (null : ce qu'il porte) ; l'objet rendu est réutilisé d'un appel à l'autre. */
    fun statsWith(item: RpgItem?): RpgStats = RpgRules.stats(state, probe, item)

    /** Le bouton ♂/♀ : l'apparence du héros, lui (0) ou elle (1). Rien d'autre ne change. */
    fun look(sex: Int) { state.sex = sex.coerceIn(0, 1) }

    /**
     * Le catalogue des dessins : l'écran le donne dès qu'il a lu ses planches. Aussitôt, tout ce que le héros
     * possède déjà entre dans les collections.
     */
    var catalog: RpgCatalog = RpgCatalog.Plain
        set(value) {
            field = value
            tag()
            for (item in state.equipped) if (item != null) found(item)
            for (item in state.bag) found(item)
            refresh()
        }

    /** Redonne son élément à chaque pièce : il vient de son dessin, il n'est pas dans la sauvegarde. */
    private fun tag() {
        for (item in state.equipped) if (item != null) { item.element = catalog.element(item); item.set = catalog.set(item) }
        for (item in state.bag) { item.element = catalog.element(item); item.set = catalog.set(item) }
    }

    init {
        if (state.finds.isEmpty()) RpgFinds.start(state)
        // Une découverte pas encore battue n'attend pas de révélation : elle se révélera après sa première victoire.
        state.findNew.removeAll(state.findFresh.toSet())
        tag()
        refresh()
        heroHp = stats.hp
    }

    /** Vrai si la collection de cet emplacement dans cette rareté a tous ses dessins (ceux des six parts du catalogue). */
    fun collectionDone(slot: RpgSlot, rarity: Int): Boolean = RpgWorld.ALL.indices.all { w ->
        java.lang.Long.bitCount(state.found[w][slot.ordinal][rarity]) >= catalog.size(slot, w)
    }

    /** Range le dessin d'une pièce dans sa collection ; rend vrai s'il est nouveau. */
    private fun found(item: RpgItem): Boolean {
        val row = state.found[item.world][item.slot.ordinal]
        val bit = 1L shl catalog.skin(item).coerceIn(0, 62)
        if (row[item.rarity.ordinal] and bit != 0L) return false
        row[item.rarity.ordinal] = row[item.rarity.ordinal] or bit
        return true
    }

    /** Range le dessin d'une pièce dans sa collection ; si elle vient de se terminer, la bande le fête. */
    private fun collect(item: RpgItem) {
        if (!found(item) || !collectionDone(item.slot, item.rarity.ordinal)) return
        events.add(RpgEvents.COLLECTED, 0.0, item.slot.ordinal)
    }

    /**
     * Range une pièce tombée ; rend vrai si elle est gardée. Le démontage automatique choisi par le joueur écarte
     * le butin ordinaire, jamais une pièce meilleure que celle portée. Quand le sac est plein ([RpgState.bagRoom]),
     * la pièce de plus basse note est démontée pour faire de la place : parfois celle qui vient de tomber.
     */
    private fun receive(item: RpgItem, bought: Boolean = false): Boolean {
        val s = state
        collect(item)
        s.tally.items[item.rarity.ordinal]++
        val better = isBetter(item)
        if (item.rarity.ordinal > s.bestRarity) s.bestRarity = item.rarity.ordinal
        // Une pièce achetée n'est pas démontée d'office : le joueur vient de la payer, il la voit d'abord.
        if (!bought && !better && item.rarity.ordinal <= s.autoDismantle) { scrap(item, fresh = true); return false }
        s.bag.add(item)
        var kept = true
        while (s.bagUsed > s.bagRoom) {
            // Les favorites ne partent jamais : la plus basse note des autres (la nouvelle venue n'en est jamais une),
            // et jamais une pièce qu'on vient d'acheter.
            var worst: RpgItem? = null; var low = 0.0
            for (other in s.bag) { if (other.favorite || (bought && other === item)) continue; val v = RpgRules.note(other); if (worst == null || v < low) { low = v; worst = other } }
            if (worst == null) break
            s.bag.remove(worst)
            scrap(worst, fresh = worst === item && !bought)
            if (worst === item) kept = false
        }
        // Une pièce achetée ne s'annonce sur la bande qu'une fois sortie de la roulette de l'antre ([announce]).
        if (kept && !bought) events.add(RpgEvents.LOOT, item.id.toDouble(), item.rarity.ordinal or if (better) RpgEvents.BETTER else 0)
        return kept
    }

    /**
     * La pièce d'un coffre encore dans la roulette de l'antre : déjà rangée dans le sac, elle ne fait briller ni
     * l'onglet Héros ni le bouton du sac avant d'être sortie (26/11, sa demande : le reflet trahissait le lot).
     */
    var rolling: RpgItem? = null

    /** La pièce d'un coffre vient de sortir de la roulette : la bande s'éclaire à sa couleur et le sac la reçoit. */
    fun announce(chest: RpgChest) {
        rolling = null
        val item = chest.item ?: return
        // Vue dans la roulette, la pièce passe maintenant par le démontage automatique comme le reste du butin
        // (26/11, sa demande : les Communes achetées restaient dans le sac pour de bon).
        if (chest.kept && item in state.bag && dismantles(item)) {
            state.bag.remove(item)
            scrap(item, fresh = true)
            return
        }
        if (chest.kept) events.add(RpgEvents.LOOT, item.id.toDouble(), item.rarity.ordinal or RpgEvents.CHEST or if (chest.better) RpgEvents.BETTER else 0)
    }

    /**
     * Démonte une pièce. [fresh] : c'est celle qui vient de tomber (démontage automatique, ou sac plein) : l'événement
     * porte son numéro, et elle reste un moment dans [scrapped] pour que la bande la montre sortir du monstre avant
     * qu'elle éclate en minerai.
     */
    private fun scrap(item: RpgItem, fresh: Boolean = false) {
        salvage(item)
        if (fresh) { recentScraps[recentAt] = item; recentAt = (recentAt + 1) % recentScraps.size }
        events.add(RpgEvents.SCRAP, if (fresh) item.id.toDouble() else 0.0, item.rarity.ordinal)
    }

    /** Ce que rend une pièce démontée : du minerai, de la poussière, et un éclat de sa rareté (pas pour une Mythique). */
    private fun salvage(item: RpgItem) {
        state.ore += RpgRules.dismantleOre(item)
        state.dust += RpgRules.dismantleDust(item)
        if (item.rarity.ordinal < state.shards.size) state.shards[item.rarity.ordinal]++
        state.tally.scrapped++
        convertShards()
    }

    /**
     * Les éclats qui ne servent plus (29/11/2026, sa demande) : façonner une rareté que le démontage automatique prend
     * ne sert à rien (la pièce serait aussitôt démontée). Les éclats qui la paieraient se changent donc tout seuls en
     * éclats de cette rareté, au meilleur prix du façonnage ([RpgRules.forgeBestPrice]), de proche en proche : avec le
     * démontage jusqu'à Commun, les éclats Usés deviennent des Communs, qui paient une Rare. Le reste attend.
     */
    private fun convertShards() {
        val s = state
        for (target in 1..minOf(s.autoDismantle, s.shards.size - 1)) {
            val price = RpgRules.forgeBestPrice(target)
            val n = s.shards[target - 1] / price
            if (n <= 0) continue
            s.shards[target - 1] -= n * price
            s.shards[target] = (s.shards[target].toLong() + n).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
        }
    }

    private val recentScraps = arrayOfNulls<RpgItem>(16)
    private var recentAt = 0

    /** La pièce démontée dès sa chute qui porte le numéro [id], tant qu'elle est parmi les dernières. */
    fun scrapped(id: Long): RpgItem? = recentScraps.firstOrNull { it?.id == id }

    // ── Actions du joueur ─────────────────────────────────────────────────────────────────────

    /** Le prix d'un coffre de la boutique. */
    fun chestPrice(): Double = RpgRules.chestPrice(state)

    fun canOpenChest(): Boolean = state.gold >= chestPrice()

    /** Coche ou décoche un emplacement de l'antre ; le dernier coché ne se décoche pas. Rend vrai si quelque chose a changé. */
    fun aimChest(slot: RpgSlot, on: Boolean): Boolean {
        val aim = state.chestAim
        if (aim[slot.ordinal] == on || (!on && aim.count { it } <= 1)) return false
        aim[slot.ordinal] = on
        return true
    }

    /**
     * Achète et ouvre un coffre ; rend ce qu'il contenait, ou null si l'or manque. Tout est décidé et rangé ici,
     * tout de suite : l'écran n'a plus qu'à le montrer.
     */
    fun openChest(): RpgChest? {
        val s = state
        val price = chestPrice()
        if (s.gold < price) return null
        // La pièce du coffre d'avant, si on a quitté l'Antre pendant sa roulette : le démontage automatique la prend ici.
        rolling = null
        sweep()
        s.gold -= price
        s.chests++
        // Un parchemin, très rare, vient seul.
        if (s.random() < RpgRules.SCROLL_CHEST) {
            s.scrolls++; s.tally.scrolls++
            return RpgChest(null, true, false, RpgChest.SCROLL, 1.0, RpgRarity.LEGENDARY.ordinal)
        }
        // Les ressources (minerai, poussière, pierres runiques) sortent de n'importe quel coffre.
        if (s.random() < RpgRules.CHEST_LOT) {
            val big = s.random() < RpgRules.CHEST_BIG
            val times = if (big) 3 else 1
            // Minerai, poussière ou pierre runique.
            val lot = intArrayOf(RpgChest.ORE, RpgChest.DUST, RpgChest.RUNE)[s.randomInt(3)]
            // Une pierre runique vient seule ; dans un gros lot, elle est plus belle.
            if (lot == RpgChest.RUNE) {
                val rune = RpgRules.rollRune(s, rich = big)
                s.runes[rune]++; s.tally.runes++
                return RpgChest(null, true, false, lot, 1.0, RpgRules.runeRarity(rune), rune)
            }
            val amount = times * RpgRules.chestLot(s, if (lot == RpgChest.ORE) RpgRules.CHEST_ORE else RpgRules.CHEST_DUST)
            if (lot == RpgChest.ORE) s.ore += amount else s.dust += amount
            return RpgChest(null, true, false, lot, amount, if (big) RpgRarity.UNCOMMON.ordinal else RpgRarity.COMMON.ordinal)
        }
        // La pièce : pour l'un des emplacements cochés, au hasard.
        val aimed = RpgSlot.ALL.indices.filter { s.chestAim[it] }.ifEmpty { RpgSlot.ALL.indices.toList() }
        val slot = aimed[s.randomInt(aimed.size)]
        val rarity = RpgRules.chestRarity(s, slot)
        val item = RpgRules.rollItem(s, RpgRules.chestDepth(s), true, 0.0, RpgSlot.ALL[slot], rarity, catalog = catalog)
        val better = isBetter(item)
        val kept = receive(item, bought = true)
        if (kept) rolling = item
        return RpgChest(item, kept, better, RpgChest.ITEM, 1.0, rarity.ordinal)
    }

    /** Le prix de la forge pour la rareté [target], en éclats de la rareté d'en dessous ([RpgRules.forgePrice]). */
    fun forgePrice(target: Int): Int = RpgRules.forgePrice(state, target)

    fun canForge(target: Int): Boolean =
        target in 1 until RpgRarity.ALL.size && state.shards[target - 1] >= forgePrice(target)

    /**
     * La forge de l'antre : des éclats paient une pièce de la rareté [target], à coup sûr, pour l'un des emplacements
     * cochés, au niveau du plus haut étage atteint (comme un coffre). Rend ce qu'elle a donné, ou null si les éclats
     * manquent.
     */
    fun forge(target: Int): RpgChest? {
        val s = state
        if (!canForge(target)) return null
        rolling = null
        sweep()
        s.shards[target - 1] -= forgePrice(target)
        val aimed = RpgSlot.ALL.indices.filter { s.chestAim[it] }.ifEmpty { RpgSlot.ALL.indices.toList() }
        val slot = aimed[s.randomInt(aimed.size)]
        val item = RpgRules.rollItem(s, RpgRules.chestDepth(s), true, 0.0, RpgSlot.ALL[slot], RpgRarity.ALL[target], catalog = catalog)
        val better = isBetter(item)
        val kept = receive(item, bought = true)
        if (kept) rolling = item
        return RpgChest(item, kept, better, RpgChest.ITEM, 1.0, target)
    }

    /** Équipe le héros d'une pièce du sac ; celle qu'elle remplace prend sa place dans le sac. */
    fun equip(item: RpgItem): Boolean {
        val s = state
        val index = s.bag.indexOf(item)
        if (index < 0) return false
        val gear = s.equipped
        val old = gear[item.slot.ordinal]
        gear[item.slot.ordinal] = item
        if (old != null) s.bag[index] = old else s.bag.removeAt(index)
        refresh()
        sweep()
        return true
    }

    /**
     * Combien de choix offre le démontage automatique : « Tout garder », puis jusqu'à Usé, Commun, Rare ; jusqu'à
     * Épique une fois que le héros a porté du Légendaire (ou mieux) à chaque emplacement, et jusqu'à Légendaire avec
     * du Mythique partout (02/12/2026, sa demande), pour de bon.
     */
    fun dismantleChoices(): Int {
        val s = state
        if (s.dismantleTier < 2) {
            val worst = RpgSlot.ALL.minOf { s.equipped[it.ordinal]?.rarity?.ordinal ?: -1 }
            val tier = when {
                worst >= RpgRarity.MYTHIC.ordinal -> 2
                worst >= RpgRarity.LEGENDARY.ordinal -> 1
                else -> 0
            }
            if (tier > s.dismantleTier) s.dismantleTier = tier
        }
        return RpgRarity.RARE.ordinal + 2 + s.dismantleTier
    }

    /** Choisit le démontage automatique ([RpgState.autoDismantle]) et l'applique tout de suite au sac. */
    fun setAutoDismantle(level: Int) {
        state.autoDismantle = level
        sweep()
        convertShards()
    }

    /**
     * Applique le démontage automatique au sac : la pièce qu'on vient d'ôter, celle gardée parce qu'elle était
     * meilleure et qui ne l'est plus, celle d'avant le réglage. Jamais une favorite ni une pièce meilleure que la portée.
     */
    /** Le démontage automatique prendrait-il cette pièce ? Jamais une favorite ni une pièce meilleure que la portée. */
    private fun dismantles(item: RpgItem): Boolean =
        !item.favorite && item.rarity.ordinal <= state.autoDismantle && !isBetter(item)

    private fun sweep(): Int {
        if (state.autoDismantle < 0) return 0
        var count = 0
        val each = state.bag.iterator()
        while (each.hasNext()) {
            val item = each.next()
            if (!dismantles(item)) continue
            each.remove()
            salvage(item)
            count++
        }
        return count
    }

    /**
     * Équipe d'un coup le héros de ce que le sac a de mieux noté pour chaque emplacement (« Auto ») ; rend le nombre de
     * pièces changées. Jamais une favorite, ni à la place d'une favorite portée ([isBetter]).
     */
    fun equipBest(): Int {
        var changed = 0
        for (slot in RpgSlot.ALL) {
            var best: RpgItem? = null
            for (item in state.bag) if (item.slot == slot && isBetter(item) && (best == null || RpgRules.note(item) > RpgRules.note(best))) best = item
            if (best != null && equip(best)) changed++
        }
        return changed
    }

    fun dismantle(item: RpgItem): Boolean {
        if (item.favorite || !state.bag.remove(item)) return false
        salvage(item)
        return true
    }

    /** Démonte d'un coup toutes les pièces de [items] qui sont dans le sac ; rend leur nombre. */
    fun dismantleAll(items: Collection<RpgItem>): Int {
        val chosen = java.util.Collections.newSetFromMap(java.util.IdentityHashMap<RpgItem, Boolean>())
        chosen.addAll(items)
        var count = 0
        val each = state.bag.iterator()
        while (each.hasNext()) {
            val item = each.next()
            if (item !in chosen || item.favorite) continue
            each.remove()
            salvage(item)
            count++
        }
        return count
    }

    /**
     * Redescend de [RpgRules.DESCEND] étages (jamais sous le premier), gratuitement : pour refaire les boss, ou pour
     * qu'un héros monté trop haut à coups de doigt retrouve des étages qu'il farme seul (sa demande du 26/11/2026).
     * Le record ne bouge pas ; un étage bonus en cours est perdu. Le héros remonte ensuite.
     */
    fun descend(): Boolean {
        val s = state
        if (s.floor <= 1) return false
        if (phase == Phase.WIN && !mimic) advance()
        s.floor = (s.floor - RpgRules.DESCEND).coerceAtLeast(1)
        s.wave = 1; s.pushing = true; s.farmWaves = 0
        s.zombie = false; s.critter = false; s.horde = false
        events.clear()
        aura = 0
        mimic = false; caught = false
        dropPortal()
        carry = 0.0; harvest = false
        refresh()
        heroHp = stats.hp
        enter(Phase.WALK)
        return true
    }

    /** La forge d'un emplacement : il faut y porter une pièce, et le minerai du niveau suivant. */
    fun canUpgrade(slot: RpgSlot): Boolean {
        val s = state
        return s.equipped[slot.ordinal] != null && s.ore >= RpgRules.forgeOre(s.forges[slot.ordinal])
    }

    /** L'affixe de pouvoir ne se refond pas. */
    fun canReroll(item: RpgItem, index: Int): Boolean =
        index in item.bonusStats.indices && item.kind(index) != RpgAffix.POWER && state.dust >= RpgRules.rerollDust(item)

    /**
     * Refonte, premier temps : la poussière est payée et un autre bonus est tiré au hasard, sans rien changer encore ;
     * le joueur le garde ([keepReforge]) ou passe (26/11, sa demande). Le nouveau garde la place du tirage dans sa
     * fourchette (comme dans Diablo) : un maximum reste un maximum. Null si la refonte est impossible.
     */
    fun reroll(item: RpgItem, index: Int): RpgReforge? {
        if (!canReroll(item, index)) return null
        val s = state
        s.dust -= RpgRules.rerollDust(item)
        val share = RpgRules.bonusShare(item.kind(index), item.bonusValues[index])
        var pick: Int
        do { pick = s.randomInt(RpgAffix.DRAWN) } while (item.bonusStats.contains(pick))
        item.rerolls++
        s.tally.rerolls++
        // Bornée à la fenêtre de tirage de la rareté : l'arrondi de l'ancienne valeur ne la fait jamais sortir.
        val kind = RpgAffix.ALL[pick]
        val value = RpgRules.bonusAt(kind, share).coerceIn(RpgRules.bonusAt(kind, item.rarity.rollLow), RpgRules.rollTop(kind, item.rarity))
        return RpgReforge(index, pick, value)
    }

    /** Refonte, second temps : le joueur garde le bonus proposé, qui remplace l'ancien. */
    fun keepReforge(item: RpgItem, offer: RpgReforge): Boolean {
        val i = offer.index
        if (i !in item.bonusStats.indices || item.kind(i) == RpgAffix.POWER) return false
        if (item.bonusStats.indices.any { it != i && item.bonusStats[it] == offer.stat }) return false
        item.bonusStats[i] = offer.stat
        item.bonusValues[i] = offer.value
        refresh()
        return true
    }

    /** Un parchemin peut monter le tirage de l'affixe [index] : il en reste un, et le tirage n'est pas déjà au maximum. */
    fun canUseScroll(item: RpgItem, index: Int): Boolean =
        state.scrolls > 0 && index in item.bonusStats.indices && item.kind(index) != RpgAffix.POWER &&
            item.bonusValues[index] < RpgRules.rollTop(item.kind(index), item.rarity) && owned(item)

    /**
     * Un parchemin retire la valeur de l'affixe [index] dans sa fourchette, sans jamais descendre (26/11, sa demande) :
     * le nouveau tirage tombe entre l'actuel et le maximum ([RpgRules.scrolled]). Plusieurs parchemins y mènent.
     */
    fun useScroll(item: RpgItem, index: Int): Boolean {
        if (!canUseScroll(item, index)) return false
        state.scrolls--
        item.bonusValues[index] = RpgRules.scrolled(item.kind(index), item.bonusValues[index], state.random(), item.rarity)
        refresh()
        return true
    }

    /** Une pierre de rang [rune] peut graver [item] : il en reste une, et la pièce est sous le plus haut étage atteint. */
    fun canEngrave(item: RpgItem, rune: Int): Boolean =
        rune in state.runes.indices && state.runes[rune] > 0 && RpgRules.engraved(state, item, rune) > item.level && owned(item)

    /** Vrai si la pièce est encore au sac ou portée : le sac plein a pu la démonter pendant qu'une bulle était ouverte. */
    private fun owned(item: RpgItem): Boolean =
        state.bag.any { it === item } || state.equipped.any { it === item }

    /** Grave une pierre runique sur une pièce (du sac ou portée) : elle monte de niveau, comme tombée plus haut. */
    fun engrave(item: RpgItem, rune: Int): Boolean {
        if (!canEngrave(item, rune)) return false
        item.level = RpgRules.engraved(state, item, rune)
        state.runes[rune]--
        state.tally.engraved++
        refresh()
        return true
    }

    /** Forge l'emplacement [slot]. Un échec ne fait rien perdre d'acquis : il coûte les matériaux et fait monter la garantie. */
    fun upgrade(slot: RpgSlot): Forge {
        if (!canUpgrade(slot)) return Forge.REFUSED
        val s = state; val k = slot.ordinal
        val forges = s.forges; val pities = s.pities
        val forge = forges[k]
        val chance = RpgRules.forgeChance(forge, pities[k])
        s.ore -= RpgRules.forgeOre(forge)
        if (s.random() * 100.0 >= chance) {
            pities[k] += RpgRules.PITY_STEP
            s.tally.forgeFails++
            return Forge.FAILED
        }
        forges[k] = forge + 1
        s.tally.forged++
        pities[k] = 0
        refresh()
        return Forge.SUCCESS
    }

    /**
     * Dégâts par seconde des coups du héros, pouvoirs compris : second coup, monstre affaibli (le dernier
     * tiers du combat), éclair des critiques, fureur ([fury] : sa part moyenne sur le combat, de 0 à 1).
     */
    private fun strikeDps(fury: Double): Double =
        stats.dps() * (1.0 + stats.power(RpgPower.DOUBLE)) * (1.0 + stats.power(RpgPower.EXECUTE) * EXECUTE_BELOW) *
            (1.0 + stats.power(RpgPower.FURY) * fury) * (1.0 + stats.power(RpgPower.BERSERK) * BERSERK_SHARE) +
            stats.attack * stats.speed * stats.crit * stats.power(RpgPower.SHOCK)

    /** Avec la foudre et la brûlure, qui ne volent pas de vie. */
    private fun heroDps(fury: Double): Double =
        strikeDps(fury) + stats.attack * (stats.power(RpgPower.STORM) / STORM_EVERY + stats.power(RpgPower.BURN) +
            spellRate(RpgSpell.HIT) + spellRate(RpgSpell.DRAIN))

    /**
     * Ce que font par seconde les sorts de sets de la sorte [kind] : une part de l'attaque (dégâts) ou de la vie (soin,
     * bouclier). Les boucliers ne s'empilent pas au combat (le plus grand reste) : seul le meilleur compte (29/11/2026,
     * le hors ligne les additionnait).
     */
    private fun spellRate(kind: RpgSpell): Double {
        var rate = 0.0
        for (n in 0 until stats.spellCount) RpgSets.ALL[stats.spells[n]].let {
            if (it.spell == kind) rate = if (kind == RpgSpell.WARD) kotlin.math.max(rate, it.share / it.every) else rate + it.share / it.every
        }
        return rate
    }

    /** La part moyenne de la fureur sur un combat de [seconds] : elle monte de 0 à 1 en [FURY_TIME], puis reste pleine. */
    private fun furyOver(seconds: Double): Double =
        if (seconds <= 0.0) 0.0 else if (seconds <= FURY_TIME) seconds / (2.0 * FURY_TIME) else 1.0 - FURY_TIME / (2.0 * seconds)

    /** Ce que fait un compagnon qui frappe, par seconde, avec l'équipement du moment (pour la taverne). */
    fun palDps(): Double = heroDps(0.5) * RpgPals.SHARE * RpgPals.boost(state)
    /** La vie que rend la soigneuse à chaque soin (au plus ce qui manque au héros). */
    fun palHeal(): Double = stats.hp * RpgPals.HEAL_SHARE * RpgPals.boost(state)

    /** Dégâts par seconde du héros, pouvoirs compris. */
    fun teamDps(fury: Double = 0.5): Double = heroDps(fury) * (1.0 + RpgPals.SHARE * RpgPals.boost(state) * palCount(healers = false))

    /** Combien de compagnons qui frappent ([healers] faux) ou qui soignent. */
    private fun palCount(healers: Boolean): Int =
        RpgPals.ALL.count { it.key in state.pals && it.perk == RpgPalPerk.NONE && (it.role == RpgPalRole.HEAL) == healers }

    /** Vie rendue au héros par seconde de combat (pouvoir de plante, soigneurs). */
    private fun healRate(): Double = stats.hp * (stats.power(RpgPower.REGROWTH) + spellRate(RpgSpell.HEAL) + spellRate(RpgSpell.WARD)) +
        stats.attack * spellRate(RpgSpell.DRAIN) * RpgSets.DRAIN_HEAL +
        palCount(healers = true) * palHeal() / RpgPals.interval(RpgPalRole.HEAL)

    // ── Hors ligne ────────────────────────────────────────────────────────────────────────────

    /** La vie d'un monstre telle que le hors ligne la compte : fauchage ([RpgPower.HARVEST]) déduit. */
    private fun foeLife(floor: Int, wave: Int): Double =
        RpgRules.foeHp(floor, wave, RpgRules.foeAt(floor, wave)) *
            (if (wave >= RpgRules.WAVES) 1.0 else 1.0 - 0.5 * stats.power(RpgPower.HARVEST))

    /** La durée d'un combat ; [fury] : la part de la fureur qu'on y compte. */
    private fun fightTime(floor: Int, wave: Int, fury: Double): Double =
        FIRST_STRIKE + foeLife(floor, wave) / ((teamDps(fury) + thornsDps(floor, wave)) *
            if (wave >= RpgRules.WAVES) 1.0 + stats.power(RpgPower.SLAYER) else 1.0)

    /** Les épines, par seconde : une part de l'attaque à chaque coup du monstre qui porte (ni esquivé, ni gelé). */
    private fun thornsDps(floor: Int, wave: Int): Double {
        if (!stats.has(RpgPower.THORNS)) return 0.0
        val f = RpgRules.foeAt(floor, wave)
        return stats.attack * stats.power(RpgPower.THORNS) * (1.0 - stats.power(RpgPower.DODGE)) * (1.0 - stats.power(RpgPower.FROST)) / f.interval
    }

    /** La fureur d'un combat dépend de sa durée, qui dépend d'elle : une durée sans elle donne sa part, et la part la durée. */
    private fun furyAt(floor: Int, wave: Int): Double =
        if (stats.has(RpgPower.FURY)) furyOver(fightTime(floor, wave, 0.0)) else 0.0

    private fun fightTime(floor: Int, wave: Int): Double = fightTime(floor, wave, furyAt(floor, wave))

    /** Vie perdue pendant un combat : pouvoirs de défense, soins et vol de vie (sur les seuls coups des héros) déduits. */
    private fun fightCost(floor: Int, wave: Int): Double {
        val f = RpgRules.foeAt(floor, wave)
        val depth = floor
        val boss = wave >= RpgRules.WAVES
        val perSecond = RpgRules.damageTaken(RpgRules.foeAttack(depth, wave, f), stats.defense, depth) *
            (1.0 - stats.power(RpgPower.STONE)) * (1.0 - stats.power(RpgPower.DODGE)) * (1.0 - stats.power(RpgPower.FROST)) / f.interval
        val fury = furyAt(floor, wave)
        val team = teamDps(fury)
        val stolen = if (team > 0.0) stats.lifesteal * foeLife(floor, wave) * strikeDps(fury) / team else 0.0
        return (perSecond - healRate()) * fightTime(floor, wave) - stolen -
            stats.hp * (stats.power(RpgPower.BARRIER) + stats.power(RpgPower.FEAST) + if (boss) stats.power(RpgPower.PHOENIX) else 0.0)
    }

    /** Le héros tient-il les vagues ordinaires de cet étage sans mourir, et dans les temps ? */
    fun sustains(floor: Int): Boolean {
        var total = 0.0
        for (w in 1 until RpgRules.WAVES) {
            if (fightTime(floor, w) > RpgRules.FIGHT_LIMIT * 0.9) return false
            val cost = fightCost(floor, w)
            if (cost > stats.hp * 0.6) return false
            total += cost
        }
        return total / (RpgRules.WAVES - 1) <= stats.hp * RpgRules.WALK_HEAL * 0.9
    }

    fun beatsBoss(floor: Int): Boolean = fightTime(floor, RpgRules.WAVES) <= RpgRules.FIGHT_LIMIT * 0.9 && fightCost(floor, RpgRules.WAVES) <= stats.hp * 0.8

    /**
     * Ce que le héros a fait pendant [seconds] d'absence, par formule (pas de simulation) : il monte
     * tant qu'il tient, puis tourne sur l'étage atteint. Rend null si l'absence est trop courte pour compter.
     */
    fun offline(seconds: Long): RpgReport? {
        if (seconds < RpgRules.OFFLINE_REPORT) return null
        val s = state
        refresh()
        var budget = min(seconds, RpgRules.OFFLINE_CAP) * RpgRules.OFFLINE_RATE
        val floor0 = s.floor
        var kills = 0L; var gold = 0.0; var drops = 0.0; var bosses = 0
        // L'absence se compte par formule, sans étage spécial : les zombies ne viennent que sous les yeux du joueur.
        s.zombie = false
        refresh()
        while (s.floor > 1 && !sustains(s.floor)) s.floor--

        fun reward(floor: Int, wave: Int, times: Double) {
            val f = RpgRules.foeAt(floor, wave)
            gold += RpgRules.goldFor(floor, f) * (1.0 + stats.gold) * times
            // Le bestiaire compte aussi ce qui est battu pendant l'absence (sans aura : elles ne viennent que sous les yeux du joueur).
            // Les dessins découverts qui viennent à cette vague sortent autant les uns que les autres : chacun en reçoit sa part.
            val boss = wave >= RpgRules.WAVES
            val pool = RpgFinds.pool(s, boss, RpgFinds.placeOf(RpgRules.foeAt(floor, wave).common), battled = true)
            val n = pool.size
            val total = times.toLong()
            if (n > 0) for (i in 0 until n) s.addKills(RpgFinds.beastOf(pool[i]), RpgFinds.drawingOf(pool[i]), total / n + if (i < total % n) 1 else 0)
        }
        val pause = (walkTime() + WIN_TIME).toDouble()
        var guard = 0
        while (guard++ < 400 && sustains(s.floor) && beatsBoss(s.floor)) {
            var time = 0.0
            for (w in 1..RpgRules.WAVES) time += fightTime(s.floor, w) + pause
            if (time > budget) break
            budget -= time
            for (w in 1..RpgRules.WAVES) reward(s.floor, w, 1.0)
            kills += RpgRules.WAVES; bosses++
            drops += (RpgRules.WAVES - 1) * RpgRules.dropChance(stats.find)
            s.floor++
        }
        // Le record d'abord : le boss de l'étage d'en dessous est bien tombé, même si le héros y redescend (comme en jeu).
        if (s.floor > s.maxFloor) s.maxFloor = s.floor
        if (s.floor > 1 && !sustains(s.floor)) s.floor--
        // Le temps qui reste : les vagues ordinaires de l'étage atteint, en boucle.
        var loop = 0.0
        for (w in 1 until RpgRules.WAVES) loop += fightTime(s.floor, w) + pause
        val loops = budget / loop
        if (loops > 0.0) {
            for (w in 1 until RpgRules.WAVES) reward(s.floor, w, loops)
            val n = (loops * (RpgRules.WAVES - 1)).toLong()
            kills += n
            drops += n * RpgRules.dropChance(stats.find)
        }
        s.gold += gold; s.tally.gold += gold
        val away = min(seconds, RpgRules.OFFLINE_CAP).toDouble()
        s.tally.awayTime += away
        s.kills += kills; s.tally.kills += kills
        s.bossKills += bosses
        s.ore += ((((kills - bosses) * RpgRules.ORE_CHANCE + bosses * RpgRules.BOSS_ORE) * (1.0 + stats.ore) + kills * stats.power(RpgPower.PROSPECT)) * RpgRules.haul(s.floor)).let { Math.floor(it) }
        // Les boules à paysage : autant qu'en laisseraient ces monstres (la part qui reste se joue aux dés).
        val globes = (kills - bosses) * RpgRules.GLOBE_CHANCE + bosses * RpgRules.GLOBE_BOSS
        val found = globes.toInt() + if (s.random() < globes % 1.0) 1 else 0
        s.globes = minOf(s.globes + found, maxOf(s.globes, RpgRules.skinsLeft(s)))
        // Les pierres runiques des boss battus (les zombies, qui en laissent toujours, ne viennent pas pendant l'absence).
        for (i in 0 until bosses) if (s.random() < RpgRules.RUNE_BOSS) { s.runes[RpgRules.rollRune(s, rich = false)]++; s.tally.runes++ }
        // Le butin : les premières pièces sont vraiment tirées, le reste est compté comme démonté.
        var kept = 0; var best = -1
        // Un boss sur deux laisse une pièce ; celles en plus des boss ([RpgPower.GREED]) comptent aussi pendant l'absence.
        val bossPieces = (bosses * (RpgRules.BOSS_DROP + stats.power(RpgPower.GREED))).toInt()
        val rolled = min(drops + bossPieces, MAX_OFFLINE_ROLLS.toDouble()).toInt()
        for (i in 0 until rolled) {
            val item = RpgRules.rollItem(s, s.floor, i < bossPieces, stats.find, catalog = catalog)
            if (receive(item)) { kept++; if (item.rarity.ordinal > best) best = item.rarity.ordinal }
        }
        val rest = (drops + bossPieces - rolled).toInt().coerceAtLeast(0)
        // Comptées comme tombées puis démontées.
        s.tally.items[RpgRarity.COMMON.ordinal] += rest; s.tally.scrapped += rest
        s.ore += rest * RpgRules.hauled(RpgRarity.COMMON.ore, s.floor)
        s.dust += rest * RpgRules.hauled(RpgRarity.COMMON.dust, s.floor)
        s.shards[RpgRarity.COMMON.ordinal] = (s.shards[RpgRarity.COMMON.ordinal].toLong() + rest).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
        convertShards()
        // Les rendez-vous garantis des étages passés pendant l'absence : ils attendent le retour sur la bande.
        discover(kill = false)
        // Le rendez-vous des compagnons dû pendant l'absence : son œuf attend à la taverne.
        palCheck(kill = false)
        s.wave = 1; s.pushing = true; s.farmWaves = 0
        refresh()
        heroHp = stats.hp
        events.clear()
        aura = 0
        mimic = false; caught = false
        dropPortal()
        carry = 0.0; harvest = false
        enter(Phase.WALK)
        return RpgReport(min(seconds, RpgRules.OFFLINE_CAP), kills, gold, (s.floor - floor0).coerceAtLeast(0), kept, best)
    }

    companion object {
        /** Délai avant le premier coup d'un combat, courte pause après une victoire, temps à terre. */
        const val FIRST_STRIKE = 0.3f
        const val WIN_TIME = 0.45f
        const val ZOMBIE_OUT = 1.1f
        const val DOWN_TIME = 1.6f
        /** Le mimic : le temps qu'il met à se montrer avant le premier coup, puis à tomber ou à se refermer. */
        const val MIMIC_INTRO = 1.1f
        const val MIMIC_OUT = 1.3f
        /** La foudre du pouvoir [RpgPower.STORM] tombe toutes les quatre secondes. */
        const val STORM_EVERY = 4f
        /** En dessous de cette part de sa vie, un monstre est « affaibli » pour le pouvoir [RpgPower.EXECUTE]. */
        const val EXECUTE_BELOW = 0.3
        /** Le pouvoir [RpgPower.FURY] est plein au bout de ce temps de combat ; [RpgPower.BERSERK] agit sous cette part de la vie. */
        const val FURY_TIME = 10f
        const val BERSERK_BELOW = 0.5
        /** Pour le calcul de l'absence : la part d'un combat où la vie est sous [BERSERK_BELOW]. */
        const val BERSERK_SHARE = 0.25
        const val MAX_OFFLINE_ROLLS = 40
    }
}
