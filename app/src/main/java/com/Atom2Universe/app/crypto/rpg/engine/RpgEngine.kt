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
        /** Coup d'un héros : valeur = dégâts, drapeau = [CRIT] ou [TAP], plus [HER] si c'est elle qui frappe. */
        const val HERO_HIT = 1
        /** Coup du monstre : valeur = dégâts, drapeau = le héros visé (0 lui, 1 elle). */
        const val FOE_HIT = 2
        /** Monstre tué : valeur = or gagné. */
        const val KILL = 3
        /** Pièce rangée dans le sac : valeur = son identifiant, drapeau = rareté, plus [BETTER] si elle est meilleure que celle portée. */
        const val LOOT = 4
        /** Pièce démontée d'office : drapeau = rareté. */
        const val SCRAP = 5
        const val LEVEL_UP = 6
        /** Étage suivant : valeur = l'étage, drapeau = 1 si le héros n'était jamais monté si haut dans ce monde. */
        const val FLOOR_UP = 7
        const val HERO_DOWN = 8
        const val SPAWN = 9
        /** Un nouveau monde vient de s'ouvrir : drapeau = ce monde. */
        const val WORLD_OPEN = 10
        /** Coup d'un compagnon : valeur = dégâts, drapeau = ce compagnon. */
        const val ALLY_HIT = 11
        /** Soin d'un compagnon : valeur = vie rendue, drapeau = ce compagnon. */
        const val ALLY_HEAL = 12
        /** Un boss a lâché le familier de son monde : drapeau = ce familier. */
        const val PET_FOUND = 13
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

        const val CRIT = 1
        const val TAP = 2
        const val HER = 4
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

    /** Les stats des deux héros réunis ; [duo] : celles de chacun (0 lui, 1 elle), qui servent au combat. */
    val stats = RpgStats()
    val duo = arrayOf(RpgStats(), RpgStats())
    private val probe = RpgStats()
    /** La note de chaque pièce du sac déjà calculée ([score]) ; [refresh] l'efface. */
    private val scores = java.util.IdentityHashMap<RpgItem, Double>()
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
    /**
     * Le coffre qui traverse la bande : de 0 (il entre) à 1 (il sort), négatif quand il n'y en a pas. C'est à
     * l'écran de le montrer et de dire quand le joueur le touche ([catchChest]).
     */
    var chest = -1f
        private set
    private var caught = false
    /** Vrai pendant le combat contre le mimic : il remplace le monstre en cours, qui revient ensuite. */
    var mimic = false
        private set
    private var keptAura = 0
    private val strikeCooldown = FloatArray(2)
    /** Secondes avant le prochain coup du monstre : son animation d'attaque commence avant que le coup porte. */
    var foeCooldown = 0f
        private set
    private var tapCooldown = 0f
    /** Secondes depuis le dernier coup porté par chaque héros, par le monstre : pour les animations. */
    val sinceStrike = FloatArray(2) { 9f }
    var sinceFoeStrike = 9f
        private set
    /** Le héros que le monstre vient de frapper : il vise l'un, puis l'autre. */
    var foeTarget = 0
        private set
    /** Ce qu'il reste du bouclier du pouvoir [RpgPower.BARRIER] : il encaisse avant la vie. */
    var barrier = 0.0
        private set
    private var revived = false
    private var stormCooldown = 0f
    /** Face à un boss ou au mimic, le pouvoir [RpgPower.SLAYER] : par combien il multiplie tous les coups de l'équipe (1 sinon). */
    private var slay = 1.0
    /** Le monstre brûle ([RpgPower.BURN]) depuis le premier coup reçu. */
    private var burning = false
    private var burnCooldown = 0f
    /** Les dégâts en trop du dernier coup fatal, à passer au monstre suivant ([RpgPower.OVERKILL]). */
    private var carry = 0.0
    /** Le prochain monstre ordinaire arrivera à moitié mort ([RpgPower.HARVEST]). */
    private var harvest = false
    private val allyCooldown = FloatArray(RpgAlly.ALL.size)
    /** Secondes depuis la dernière action de chaque compagnon, dans l'ordre de [RpgAlly]. */
    val sinceAlly = FloatArray(RpgAlly.ALL.size) { 9f }

    /** À rappeler après tout changement d'équipement ou de niveau. */
    fun refresh() {
        RpgRules.fighter(state, duo[0], 0)
        RpgRules.fighter(state, duo[1], 1)
        RpgRules.combine(duo[0], duo[1], stats)
        scores.clear()
        if (heroHp > stats.hp) heroHp = stats.hp
        face()
    }

    /** Règle le combat en cours sur le monstre (un boss ?) : à chaque monstre, et dès que l'équipement change. */
    private fun face() {
        slay = if (mimic || foe.boss) 1.0 + stats.power(RpgPower.SLAYER) else 1.0
    }

    private fun enter(p: Phase) {
        phase = p; phaseTime = 0f
        if (p == Phase.WALK) foePick = kotlin.random.Random.nextInt(1 shl 20)
    }

    fun step(dt: Float) {
        phaseTime += dt; sinceStrike[0] += dt; sinceStrike[1] += dt; sinceFoeStrike += dt
        for (i in sinceAlly.indices) sinceAlly[i] += dt
        state.skinTime += dt
        state.tally.playTime += dt; state.tally.worldTime[state.world] += dt
        if (tapCooldown > 0f) tapCooldown -= dt
        roam(dt)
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

    /** Le coffre baladeur : il attend son tour, traverse, repart. Touché, le combat commence dès que les héros sont debout. */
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

    /** Le coffre était un mimic : les héros, reposés, l'affrontent à la place du monstre en cours. */
    private fun ambush() {
        val s = state
        caught = false; mimic = true
        keptAura = aura; aura = 0
        foe = RpgFoe.BOAR
        foeMaxHp = RpgRules.foeHp(s.depth(), RpgRules.WAVES, RpgFoe.KING) * RpgRules.MIMIC_HP / hunted(RpgRules.MIMIC)
        foeHp = foeMaxHp
        // Ses coups : ceux d'un slime d'avant [RpgRules.COMMON_HP] (les monstres ordinaires frappent désormais moins fort).
        foeAttack = RpgRules.foeAttack(s.depth(), 1, RpgFoe.SLIME) * RpgRules.COMMON_HP
        heroHp = stats.hp
        engage(MIMIC_INTRO)
        events.add(RpgEvents.MIMIC, 0.0, 0)
        enter(Phase.FIGHT)
    }

    /** Fin du combat contre le mimic, gagné ou non : les héros reprennent leur chemin là où ils l'avaient laissé. */
    private fun leave() {
        mimic = false
        aura = keptAura
        heroHp = stats.hp
        enter(Phase.WALK)
    }

    private fun lootMimic() {
        val s = state
        foeHp = 0.0
        s.slain[RpgRules.MIMIC]++
        val gold = RpgRules.goldFor(s.depth(), RpgFoe.KING) * RpgRules.MIMIC_GOLD * (1.0 + stats.gold)
        s.gold += gold; s.tally.gold += gold
        s.ore += share(RpgRules.MIMIC_ORE * (1.0 + stats.ore)); s.dust += RpgRules.MIMIC_DUST
        if (s.foodOpen) s.food += RpgRules.foodLot(s, RpgRules.MIMIC_FOOD.toDouble())
        events.add(RpgEvents.MIMIC, gold, 1)
        receive(RpgRules.rollItem(s, s.depth(), true, stats.find, catalog = catalog))
        // Le mimic vaut un boss pour les pouvoirs des pièces.
        for (i in 0 until share(stats.power(RpgPower.GREED))) receive(RpgRules.rollItem(s, s.depth(), true, stats.find, catalog = catalog))
        if (s.random() < RpgRules.RUNE_MIMIC) gainRune(rich = true)
        if (s.random() < RpgRules.SCROLL_MIMIC) { s.scrolls++; s.tally.scrolls++; events.add(RpgEvents.SCROLL, 0.0, 0) }
        enter(Phase.WIN)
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
    private fun share(power: Double): Int {
        if (power <= 0.0) return 0
        val sure = power.toInt()
        return if (power - sure > 0.0 && state.random() < power - sure) sure + 1 else sure
    }

    private fun spawn() {
        val s = state
        foe = RpgRules.foeAt(s.floor, s.wave)
        if (foe.boss) aura = 0
        beast = RpgRules.beast(s.world, s.floor, s.wave, s.zombie, s.bossTurn, s.critter, s.horde)
        drawing = RpgRules.drawing(beast, foePick)
        // Plus costaud sous une aura ; plus fragile quand le bestiaire le connaît bien (cela vaut pour tous les coups).
        foeMaxHp = RpgRules.foeHp(s.depth(), s.wave, foe) * (if (aura != 0) RpgRules.AURA_HP else 1.0) *
            (if (foe.boss && s.zombie) RpgRules.ZOMBIE_BOSS_HP else 1.0) / hunted(beast, drawing)
        foeHp = foeMaxHp
        foeAttack = RpgRules.foeAttack(s.depth(), s.wave, foe)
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
        val s = state
        // Celui qui marche devant frappe le premier, l'autre un quart de seconde après ; le monstre vise d'abord celui de devant.
        strikeCooldown[s.lead] = wait + FIRST_STRIKE; strikeCooldown[1 - s.lead] = wait + FIRST_STRIKE + 0.25f
        foeTarget = 1 - s.lead
        foeCooldown = wait + foe.interval * 0.6f
        // Chacun part avec un petit décalage : leurs coups ne tombent pas tous ensemble.
        for (i in allyCooldown.indices) allyCooldown[i] = wait + RpgAlly.ALL[i].interval * (0.4f + 0.1f * i)
        barrier = stats.hp * stats.power(RpgPower.BARRIER)
        revived = false
        stormCooldown = wait + STORM_EVERY
        burning = false; burnCooldown = 1f
        face()
    }

    /**
     * Par combien le bestiaire divise la vie d'un monstre : ses dégâts en plus contre son dessin [drawing] (-1 : la
     * moyenne de ses dessins, quand on ne sait pas lequel viendra).
     */
    private fun hunted(beast: Int, drawing: Int = -1): Double =
        1.0 + (if (drawing < 0) RpgRules.beastBonus(state, beast) else RpgRules.beastBonus(state, beast, drawing)) / 100.0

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
        for (who in 0..1) {
            strikeCooldown[who] -= dt
            if (strikeCooldown[who] > 0f) continue
            strikeCooldown[who] += (1.0 / duo[who].speed).toFloat()
            strike(who)
            if (phase != Phase.FIGHT) return
            // Pouvoir : un second coup dans la foulée.
            if (stats.has(RpgPower.DOUBLE) && state.random() < stats.power(RpgPower.DOUBLE)) {
                strike(who)
                if (phase != Phase.FIGHT) return
            }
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
        // Les compagnons : chacun à son rythme, un coup ou un soin.
        val s = state
        for (i in allyCooldown.indices) {
            if (s.allies[i] <= 0) continue
            allyCooldown[i] -= dt
            if (allyCooldown[i] > 0f) continue
            val ally = RpgAlly.ALL[i]
            allyCooldown[i] += ally.interval
            sinceAlly[i] = 0f
            val scale = ally.power * RpgRules.allyScale(ally, s.allies[i])
            if (ally.heals) {
                val heal = stats.hp * scale
                heroHp = min(stats.hp, heroHp + heal)
                events.add(RpgEvents.ALLY_HEAL, heal, i)
            } else {
                val damage = stats.dps() * scale * (0.9 + 0.2 * s.random()) * slay * (1.0 + stats.power(RpgPower.COMMANDER))
                foeHp -= damage; state.tally.damage += damage
                events.add(RpgEvents.ALLY_HIT, damage, i)
                if (foeHp <= 0.0) { kill(); return }
            }
        }
        foeCooldown -= dt
        if (foeCooldown <= 0f) {
            // Pouvoir d'eau : le monstre, engourdi, frappe moins souvent.
            foeCooldown += (foe.interval / (1.0 - stats.power(RpgPower.FROST))).toFloat()
            foeTarget = 1 - foeTarget
            sinceFoeStrike = 0f
            // Pouvoir : le coup est esquivé, il ne se passe rien d'autre.
            if (stats.has(RpgPower.DODGE) && state.random() < stats.power(RpgPower.DODGE)) {
                events.add(RpgEvents.POWER, 0.0, RpgPower.DODGE.ordinal)
                return
            }
            val hit = foeAttack * (0.9 + 0.2 * state.random())
            // La défense de celui qui est visé, puis le pouvoir de terre.
            val raw = RpgRules.damageTaken(hit, duo[foeTarget].defense) * (1.0 - stats.power(RpgPower.STONE))
            // Le bouclier encaisse d'abord.
            val absorbed = min(barrier, raw)
            barrier -= absorbed
            val damage = raw - absorbed
            heroHp -= damage; state.tally.hurt += damage
            events.add(RpgEvents.FOE_HIT, damage, foeTarget)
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
     * Un toucher sur la bande : un coup en plus, tout de suite. Il vaut une part des dégâts de toute l'équipe,
     * pour aider autant au sixième monde qu'au premier, et ne vole pas de vie : il aide, il ne joue pas à la place.
     */
    fun tap() {
        state.tally.taps++
        if (phase != Phase.FIGHT || tapCooldown > 0f || (mimic && phaseTime < MIMIC_INTRO)) return
        tapCooldown = RpgRules.TAP_DELAY
        val damage = teamDps() * slay * RpgRules.TAP_SHARE * (1.0 + stats.tap) * (0.9 + 0.2 * state.random())
        foeHp -= damage; dealt(damage); state.tally.tapHits++
        events.add(RpgEvents.HERO_HIT, damage, RpgEvents.TAP)
        if (foeHp <= 0.0) kill()
    }

    /** Des dégâts d'un seul tenant (un coup, un toucher, un éclair, une brûlure) : pour les stats. */
    private fun dealt(damage: Double) {
        val t = state.tally
        t.damage += damage
        if (damage > t.bestHit) t.bestHit = damage
    }

    /** Les héros tombent : pour les stats, une défaite (face à un boss ou non). */
    private fun down() {
        state.tally.downs++
        if (foe.boss) state.tally.bossDowns++
        events.add(RpgEvents.HERO_DOWN)
        enter(Phase.DOWN)
    }

    /** Un coup du héros [who], avec son attaque et ses critiques à lui ; les pouvoirs des pièces servent aux deux. */
    private fun strike(who: Int) {
        val own = duo[who]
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
        sinceStrike[who] = 0f
        events.add(RpgEvents.HERO_HIT, damage, (if (crit) RpgEvents.CRIT else 0) or (if (who == 1) RpgEvents.HER else 0))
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
        val special = aura
        val rich = if (special != 0) RpgRules.AURA_HP else 1.0
        if (special != 0) s.addKills(beast, drawing, 1, aura = true)
        val gold = RpgRules.goldFor(s.depth(), foe) * (1.0 + stats.gold) * rich
        s.gold += gold; s.tally.gold += gold
        events.add(RpgEvents.KILL, gold, foe.ordinal)
        when (RpgAura.ALL[special]) {
            RpgAura.ORE -> { val o = share(RpgRules.AURA_ORE * (1.0 + stats.ore)); s.ore += o; events.add(RpgEvents.AURA, o.toDouble(), special) }
            RpgAura.DUST -> { s.dust += RpgRules.AURA_DUST; events.add(RpgEvents.AURA, RpgRules.AURA_DUST.toDouble(), special) }
            RpgAura.FOOD -> { val f = RpgRules.foodLot(s, RpgRules.AURA_FOOD.toDouble()); s.food += f; events.add(RpgEvents.AURA, f.toDouble(), special) }
            RpgAura.LOOT -> {
                events.add(RpgEvents.AURA, 0.0, special)
                receive(RpgRules.rollItem(s, s.depth(), true, stats.find, rarity = RpgRules.auraRarity(s, stats.find), catalog = catalog))
            }
            RpgAura.NONE -> {}
        }
        // Le minerai des monstres : l'affixe [RpgAffix.ORE] en ajoute.
        if (foe.boss) { s.ore += share(RpgRules.BOSS_ORE * (1.0 + stats.ore)); if (s.foodOpen) s.food += RpgRules.foodLot(s, RpgRules.BOSS_FOOD.toDouble()) }
        else { s.ore += share(RpgRules.ORE_CHANCE * (1.0 + stats.ore)); if (s.foodOpen) s.food += RpgRules.foodLot(s, RpgRules.FOOD_CHANCE) }
        s.ore += share(stats.power(RpgPower.PROSPECT))
        if (addXp(RpgRules.xpFor(s.world, s.floor, foe) * rich * (1.0 + stats.power(RpgPower.SCHOLAR))) > 0) { heroHp = stats.hp; events.add(RpgEvents.LEVEL_UP, s.level.toDouble()) }
        addPetXp(s.world, if (foe.boss) RpgRules.PET_BOSS_KILLS else RpgRules.COMMON_HP)
        // Le chef d'un étage bonus laisse toujours une pièce, un autre boss une fois sur deux ([RpgRules.BOSS_DROP]).
        val chief = foe.boss && s.zombie
        fun bossPiece(): RpgItem = RpgRules.rollItem(s, s.depth(), true, stats.find, catalog = catalog)
        // Aucune pièce offerte au début (sa demande du 23/11/2026) : tout le butin vient du tirage.
        if (foe.boss) { if (chief || s.random() < RpgRules.BOSS_DROP) receive(bossPiece()) }
        else if (s.random() < RpgRules.dropChance(stats.find) * (if (s.zombie) RpgRules.ZOMBIE_DROP else 1.0))
            receive(RpgRules.rollItem(s, s.depth(), false, stats.find, catalog = catalog))
        if (foe.boss) for (i in 0 until share(stats.power(RpgPower.GREED))) receive(bossPiece())
        // Le chef des zombies laisse toujours une pierre runique ; un autre boss, parfois.
        if (chief) gainRune(rich = true)
        else if (foe.boss && s.random() < RpgRules.RUNE_BOSS) gainRune(rich = false)
        if (foe.boss && s.pets[s.world] == 0 && (s.floor >= RpgRules.PET_FLOOR || s.random() < RpgRules.PET_CHANCE)) findPet(s.world)
        rollGlobe(foe.boss)
        turnSkin()
        enter(Phase.WIN)
    }

    /** Très rarement, une boule à paysage, tant qu'il reste des décors à gagner pour elle ([RpgRules.GLOBE_CHANCE]). */
    private fun rollGlobe(boss: Boolean) {
        val s = state
        // Une boule du monde où l'on se bat, tant que ses boules gardées ne suffisent pas pour ses décors qui restent.
        if (s.globesIn[s.world] >= RpgRules.skinsLeft(s, s.world) || s.random() >= if (boss) RpgRules.GLOBE_BOSS else RpgRules.GLOBE_CHANCE) return
        s.globesIn[s.world]++
        events.add(RpgEvents.GLOBE, 0.0, 0)
    }

    /** Le roulement des décors : après [RpgRules.SKIN_TURN] secondes, au monstre battu, la bande passe au suivant ([nextSkin]). */
    private fun turnSkin() {
        val s = state
        if (s.skinTime < RpgRules.SKIN_TURN) return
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
     * Secoue une boule à paysage : elle donne un décor pas encore gagné du monde où elle est tombée, au hasard, qui
     * entre aussitôt dans le roulement. Une boule du monde où l'on se bat d'abord, sinon celle d'un autre monde. Rend
     * son rang dans [RpgSkins.KEYS], ou -1 s'il n'y a pas de boule (ou plus rien à gagner dans son monde).
     */
    fun shakeGlobe(): Int {
        val s = state
        val world = if (s.globesIn[s.world] > 0) s.world else s.globesIn.indices.firstOrNull { s.globesIn[it] > 0 } ?: return -1
        val left = RpgSkins.KEYS.indices.filter { RpgSkins.HOME[it] == world && RpgSkins.KEYS[it] !in s.skins }
        if (left.isEmpty()) return -1
        s.globesIn[world]--
        val won = left[s.randomInt(left.size)]
        s.skins += RpgSkins.KEYS[won]
        s.skinTurns += RpgSkins.KEYS[won]
        return won
    }

    private fun findPet(pet: Int) {
        val s = state
        s.pets[pet] = 1
        refresh()
        events.add(RpgEvents.PET_FOUND, 0.0, pet)
    }

    /** L'expérience va au monde où le héros se bat : c'est la stat de ce monde qui monte. Rend le nombre de niveaux gagnés. */
    private fun addXp(xp: Double): Int {
        val s = state
        s.xp += xp
        var gained = 0
        while (s.xp >= RpgRules.xpToNext(s.worldLevel)) { s.xp -= RpgRules.xpToNext(s.worldLevel); s.worldLevel++; gained++ }
        if (gained > 0) refresh()
        return gained
    }

    /** Au-delà de l'étage [RpgWorld.GATE], chaque combat contre un boss du monde, gagné ou perdu, passe la main à l'autre. */
    private fun bossDone() {
        val s = state
        if (s.floor > RpgWorld.GATE && !s.zombie) s.bossTurn++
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
            bossDone()
            s.floor++; s.wave = 1
            // Plus de tirage d'étage bonus après un boss (sa demande du 24/11/2026) : ils viennent après n'importe
            // quel combat, très rarement ([RpgRules.BONUS_ANY_FIGHT]).
            val record = s.floor > s.maxFloor
            if (record) {
                s.maxFloor = s.floor
                if (s.floor == RpgWorld.GATE + 1 && s.world < RpgWorld.ALL.size - 1) events.add(RpgEvents.WORLD_OPEN, 0.0, s.world + 1)
            }
            events.add(RpgEvents.FLOOR_UP, s.floor.toDouble(), if (record) 1 else 0)
            return
        }
        // Très rarement, un monstre ordinaire battu ouvre un étage bonus : il commence à sa première vague.
        if (!s.zombie && s.random() < RpgRules.BONUS_ANY_FIGHT) {
            s.zombie = true
            bonusKind()
            s.tally.bonusMet[if (s.horde) RpgTally.CAMP else if (s.critter) RpgTally.WOODS else RpgTally.YARD]++
            s.wave = 1
            refresh()
            return
        }
        if (!s.pushing && ++s.farmWaves >= RpgRules.FARM_BEFORE_RETRY) { s.pushing = true; s.farmWaves = 0 }
        s.wave++
        if (s.wave >= RpgRules.WAVES && !s.pushing) s.wave = 1
    }

    /**
     * Lequel des trois étages bonus, à parts égales : cimetière, forêt des critters ou camp de la horde
     * ([RpgRules.CRITTER_SHARE], [RpgRules.HORDE_SHARE]).
     */
    private fun bonusKind() {
        val s = state
        val kind = s.random()
        s.critter = kind < RpgRules.CRITTER_SHARE
        s.horde = !s.critter && kind < RpgRules.CRITTER_SHARE + RpgRules.HORDE_SHARE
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
        if (foe.boss) bossDone()
        // Battu par le vrai boss de l'étage (pas le chef des zombies) : son crâne reste rouge tant que l'étage n'est pas passé.
        if (foe.boss && !s.zombie) s.bossLost = s.floor
        if (!foe.boss && s.floor > 1) s.floor--
        val graveyard = s.zombie
        s.pushing = false; s.farmWaves = 0; s.wave = 1
        s.zombie = false; s.critter = false; s.horde = false
        // Quitter un étage bonus change l'élément des monstres : la note de l'équipe est à refaire.
        if (graveyard) refresh()
        heroHp = stats.hp
        enter(Phase.WALK)
    }

    // ── Butin ─────────────────────────────────────────────────────────────────────────────────

    /**
     * Vrai si la pièce rendrait l'équipe nettement plus forte, portée par le héros [who] à la place de la sienne (à
     * forge égale : c'est celle de l'emplacement). [who] négatif : par l'un ou par l'autre. Jamais une favorite, ni à
     * la place d'une favorite portée : le joueur l'a choisie, elle reste.
     */
    fun isBetter(item: RpgItem, who: Int = -1): Boolean =
        if (who < 0) isBetter(item, 0) || isBetter(item, 1) else gain(item, who) > 0.0

    /**
     * La note de l'équipe si le héros [who] portait [item], ou 0 si elle ne vaut pas l'échange. Pour valoir
     * l'échange, la note doit monter d'au moins [BETTER] et la force au combat ne pas baisser de plus de
     * [FIGHT_KEEP] : de l'or en plus ne rachète jamais une équipe qui frappe moins fort.
     */
    private fun gain(item: RpgItem, who: Int): Double {
        if (item.favorite || state.gear(who)[item.slot.ordinal]?.favorite == true) return 0.0
        val with = RpgRules.stats(state, probe, item, who)
        return if (with.power >= stats.power * BETTER && with.fight >= stats.fight * FIGHT_KEEP) with.power else 0.0
    }

    /** Puissance de l'équipe si le héros [who] portait [item]. */
    fun powerWith(item: RpgItem, who: Int = state.lead): Double = RpgRules.stats(state, probe, item, who).power

    /**
     * Le potentiel de [item] : [powerWith] si des pierres runiques la montaient au plus haut niveau possible
     * ([RpgRules.runeCap]), ses affixes tels qu'ils sont (26/11, sa demande : le tri « Par potentiel » du sac).
     */
    fun potentialWith(item: RpgItem, who: Int = state.lead): Double {
        val was = item.level
        item.level = maxOf(was, RpgRules.runeCap(state))
        try { return powerWith(item, who) } finally { item.level = was }
    }

    /** Les stats de l'équipe si le héros [who] portait [item] ; l'objet rendu est réutilisé d'un appel à l'autre. */
    fun statsWith(item: RpgItem, who: Int = state.lead): RpgStats = RpgRules.stats(state, probe, item, who)

    /** Les stats du héros [who] seul s'il portait [item] (null : ce qu'il porte) ; l'objet rendu est réutilisé d'un appel à l'autre. */
    fun heroWith(item: RpgItem?, who: Int = state.lead): RpgStats = RpgRules.fighter(state, solo, who, item)
    private val solo = RpgStats()

    /** Le joueur choisit qui marche devant : c'est aussi celui que sa fiche habille. */
    fun lead(who: Int) { state.lead = who.coerceIn(0, 1) }

    /**
     * Le catalogue des dessins : l'écran le donne dès qu'il a lu ses planches. Aussitôt, tout ce que les héros
     * possèdent déjà entre dans les collections, et les collections terminées sont recomptées.
     */
    var catalog: RpgCatalog = RpgCatalog.Plain
        set(value) {
            field = value
            tag()
            for (who in 0..1) for (item in state.gear(who)) if (item != null) note(item)
            for (item in state.bag) note(item)
            recount()
        }

    /** Redonne son élément à chaque pièce : il vient de son dessin, il n'est pas dans la sauvegarde. */
    private fun tag() {
        for (who in 0..1) for (item in state.gear(who)) if (item != null) item.element = catalog.element(item)
        for (item in state.bag) item.element = catalog.element(item)
    }

    // Une partie relue arrive avec ses collections : celles qui sont terminées comptent dès le départ.
    init {
        tag()
        recount()
        heroHp = stats.hp
    }

    /** Vrai si la collection de cet emplacement, dans ce monde et cette rareté, a tous ses dessins. */
    fun collectionDone(world: Int, slot: RpgSlot, rarity: Int): Boolean =
        java.lang.Long.bitCount(state.found[world][slot.ordinal][rarity]) >= catalog.size(slot, world)

    /** Recompte les collections terminées de chaque emplacement, puis refait les stats. */
    private fun recount() {
        val s = state
        for (slot in RpgSlot.ALL) {
            var n = 0
            for (w in RpgWorld.ALL.indices) for (r in RpgRarity.ALL.indices) if (collectionDone(w, slot, r)) n++
            s.complete[slot.ordinal] = n
        }
        refresh()
    }

    /** Note le dessin d'une pièce dans sa collection ; rend vrai s'il est nouveau. */
    private fun note(item: RpgItem): Boolean {
        val row = state.found[item.world][item.slot.ordinal]
        val bit = 1L shl catalog.skin(item).coerceIn(0, 62)
        if (row[item.rarity.ordinal] and bit != 0L) return false
        row[item.rarity.ordinal] = row[item.rarity.ordinal] or bit
        return true
    }

    /** Range le dessin d'une pièce dans sa collection ; si elle vient de se terminer, la pièce portée à cet emplacement se renforce. */
    private fun collect(item: RpgItem) {
        if (!note(item) || !collectionDone(item.world, item.slot, item.rarity.ordinal)) return
        state.complete[item.slot.ordinal]++
        refresh()
        events.add(RpgEvents.COLLECTED, 0.0, item.slot.ordinal)
    }

    /**
     * Ce que vaut une pièce pour l'équipe, portée par celui des deux héros à qui elle sert le plus. Gardé en mémoire
     * ([scores]) tant que rien ne change chez les héros : un sac plein se trie à chaque butin.
     */
    private fun score(item: RpgItem): Double = scores.getOrPut(item) {
        maxOf(RpgRules.stats(state, probe, item, 0).power, RpgRules.stats(state, probe, item, 1).power)
    }

    /**
     * Range une pièce tombée ; rend vrai si elle est gardée. Le démontage automatique choisi par le joueur écarte
     * le butin ordinaire, jamais une pièce meilleure que celle portée. Quand le sac est plein ([RpgState.bagRoom]),
     * la pièce la moins utile est démontée pour faire de la place : parfois celle qui vient de tomber.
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
        while (s.bag.size > s.bagRoom) {
            // Les favorites ne partent jamais : la moins utile des autres (la nouvelle venue n'en est jamais une), et
            // jamais une pièce qu'on vient d'acheter.
            var worst: RpgItem? = null; var low = 0.0
            for (other in s.bag) { if (other.favorite || (bought && other === item)) continue; val v = score(other); if (worst == null || v < low) { low = v; worst = other } }
            if (worst == null) break
            s.bag.remove(worst)
            scores.remove(worst)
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
            state.bag.remove(item); scores.remove(item)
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
        state.tally.scrapped++
        state.ore += RpgRules.dismantleOre(item)
        state.dust += RpgRules.dismantleDust(item)
        if (fresh) { recentScraps[recentAt] = item; recentAt = (recentAt + 1) % recentScraps.size }
        events.add(RpgEvents.SCRAP, if (fresh) item.id.toDouble() else 0.0, item.rarity.ordinal)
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
            return RpgChest(null, true, false, RpgChest.SCROLL, 1, RpgRarity.LEGENDARY.ordinal)
        }
        // Les ressources (minerai, poussière, vivres, pierres runiques) sortent de n'importe quel coffre.
        if (s.random() < RpgRules.CHEST_LOT) {
            val big = s.random() < RpgRules.CHEST_BIG
            val times = if (big) 3 else 1
            // Sans compagnon à nourrir, pas de vivres : minerai, poussière ou pierre runique.
            val lot = if (s.foodOpen) 1 + s.randomInt(4) else intArrayOf(RpgChest.ORE, RpgChest.DUST, RpgChest.RUNE)[s.randomInt(3)]
            // Une pierre runique vient seule ; dans un gros lot, elle est plus belle.
            if (lot == RpgChest.RUNE) {
                val rune = RpgRules.rollRune(s, rich = big)
                s.runes[rune]++; s.tally.runes++
                return RpgChest(null, true, false, lot, 1, RpgRules.runeRarity(rune), rune)
            }
            val amount = times * RpgRules.chestLot(s, when (lot) { RpgChest.ORE -> RpgRules.CHEST_ORE; RpgChest.DUST -> RpgRules.CHEST_DUST; else -> RpgRules.CHEST_FOOD })
            when (lot) { RpgChest.ORE -> s.ore += amount; RpgChest.DUST -> s.dust += amount; else -> s.food += amount }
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
        return RpgChest(item, kept, better, RpgChest.ITEM, 1, rarity.ordinal)
    }

    /** Équipe le héros [who] d'une pièce du sac ; celle qu'elle remplace prend sa place dans le sac. */
    fun equip(item: RpgItem, who: Int = state.lead): Boolean {
        val s = state
        val index = s.bag.indexOf(item)
        if (index < 0) return false
        val gear = s.gear(who)
        val old = gear[item.slot.ordinal]
        gear[item.slot.ordinal] = item
        if (old != null) s.bag[index] = old else s.bag.removeAt(index)
        refresh()
        sweep()
        return true
    }

    /** Choisit le démontage automatique ([RpgState.autoDismantle]) et l'applique tout de suite au sac. */
    fun setAutoDismantle(level: Int) {
        state.autoDismantle = level
        sweep()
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
            scores.remove(item)
            state.ore += RpgRules.dismantleOre(item)
            state.dust += RpgRules.dismantleDust(item)
            state.tally.scrapped++
            count++
        }
        return count
    }

    /** Équipe d'un coup le héros [who] de tout ce que le sac a de meilleur pour lui ; rend le nombre de pièces changées. */
    fun equipBest(who: Int = state.lead): Int {
        var changed = 0
        // Chaque échange rend l'équipe plus forte : la boucle s'arrête d'elle-même, la limite n'est qu'une sécurité.
        while (changed < 64) {
            var best: RpgItem? = null
            var bestPower = 0.0
            for (item in state.bag) { val p = gain(item, who); if (p > bestPower) { bestPower = p; best = item } }
            if (best == null || !equip(best, who)) break
            changed++
        }
        return changed
    }

    fun dismantle(item: RpgItem): Boolean {
        if (item.favorite || !state.bag.remove(item)) return false
        scores.remove(item)
        state.ore += RpgRules.dismantleOre(item)
        state.dust += RpgRules.dismantleDust(item)
        state.tally.scrapped++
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
            scores.remove(item)
            state.ore += RpgRules.dismantleOre(item)
            state.dust += RpgRules.dismantleDust(item)
            state.tally.scrapped++
            count++
        }
        return count
    }

    /**
     * Part se battre dans un autre monde déjà ouvert ; il y reprend là où il l'avait laissé : même étage, même vague,
     * et s'il tournait sur les vagues ordinaires avant de retenter le boss, il y tourne encore. Chaque monde garde les siens.
     */
    fun travel(world: Int): Boolean {
        val s = state
        if (world == s.world || world !in RpgWorld.ALL.indices || !s.unlocked(world)) return false
        // Le monstre vient de tomber (son butin est déjà donné) : sa vague, ou l'étage pour un boss, est acquise avant de partir.
        if (phase == Phase.WIN && !mimic) advance()
        s.world = world
        heroHp = stats.hp
        events.clear()
        aura = 0
        mimic = false; caught = false
        carry = 0.0; harvest = false
        // Les éléments comptent autrement ici : la note de l'équipe et des pièces est à refaire.
        refresh()
        heroHp = stats.hp
        enter(Phase.WALK)
        return true
    }

    /**
     * Redescend de [RpgRules.DESCEND] étages dans le monde en cours (jamais sous le premier), gratuitement : pour refaire
     * les boss, ou pour qu'une équipe montée trop haut à coups de doigt retrouve des étages qu'elle farme seule (sa
     * demande du 26/11/2026). Le record ne bouge pas ; un étage bonus en cours est perdu. L'équipe remonte ensuite.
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
        carry = 0.0; harvest = false
        refresh()
        heroHp = stats.hp
        enter(Phase.WALK)
        return true
    }

    /** La forge d'un emplacement : il faut y porter une pièce, et de quoi payer le niveau suivant. */
    fun canUpgrade(slot: RpgSlot, who: Int = state.lead): Boolean {
        val s = state; val forge = s.forgesOf(who)[slot.ordinal]
        return s.gear(who)[slot.ordinal] != null &&
            s.gold >= RpgRules.forgeGold(forge) && s.ore >= RpgRules.forgeOre(forge)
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
        return RpgReforge(index, pick, RpgRules.bonusAt(RpgAffix.ALL[pick], share))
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
            item.bonusValues[index] < item.kind(index).high && owned(item)

    /**
     * Un parchemin retire la valeur de l'affixe [index] dans sa fourchette, sans jamais descendre (26/11, sa demande) :
     * le nouveau tirage tombe entre l'actuel et le maximum ([RpgRules.scrolled]). Plusieurs parchemins y mènent.
     */
    fun useScroll(item: RpgItem, index: Int): Boolean {
        if (!canUseScroll(item, index)) return false
        state.scrolls--
        item.bonusValues[index] = RpgRules.scrolled(item.kind(index), item.bonusValues[index], state.random())
        refresh()
        return true
    }

    /** Une pierre de rang [rune] peut graver [item] : il en reste une, et la pièce est sous le plus haut étage atteint. */
    fun canEngrave(item: RpgItem, rune: Int): Boolean =
        rune in state.runes.indices && state.runes[rune] > 0 && RpgRules.engraved(state, item, rune) > item.level && owned(item)

    /** Vrai si la pièce est encore au sac ou portée : le sac plein a pu la démonter pendant qu'une bulle était ouverte. */
    private fun owned(item: RpgItem): Boolean =
        state.bag.any { it === item } || state.equipped.any { it === item } || state.equippedHer.any { it === item }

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
    fun upgrade(slot: RpgSlot, who: Int = state.lead): Forge {
        if (!canUpgrade(slot, who)) return Forge.REFUSED
        val s = state; val k = slot.ordinal
        val forges = s.forgesOf(who); val pities = s.pitiesOf(who)
        val forge = forges[k]
        val chance = RpgRules.forgeChance(forge, pities[k])
        s.gold -= RpgRules.forgeGold(forge)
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

    // ── Compagnons et familiers ───────────────────────────────────────────────────────────────

    fun canRecruit(ally: RpgAlly): Boolean = state.allies[ally.ordinal] == 0 && state.unlocked(ally.world) &&
        state.gold >= RpgRules.recruitGold(ally) && state.food >= RpgRules.recruitFood(ally)

    /** Recrute un compagnon : il se bat aussitôt avec le héros. */
    fun recruit(ally: RpgAlly): Boolean {
        if (!canRecruit(ally)) return false
        val s = state
        s.gold -= RpgRules.recruitGold(ally)
        s.food -= RpgRules.recruitFood(ally)
        s.allies[ally.ordinal] = 1
        refresh()
        return true
    }

    /** Un compagnon ne dépasse jamais le niveau de son monde : pour le faire grandir, on y retourne. */
    fun canTrain(ally: RpgAlly): Boolean {
        val level = state.allies[ally.ordinal]
        return level in 1 until state.levels[ally.world] && state.food >= RpgRules.trainFood(level)
    }

    fun train(ally: RpgAlly): Boolean {
        if (!canTrain(ally)) return false
        val s = state
        val level = s.allies[ally.ordinal]
        s.food -= RpgRules.trainFood(level)
        s.allies[ally.ordinal] = level + 1
        refresh()
        return true
    }

    /**
     * Le familier du monde [world] grandit avec les monstres que le héros y bat ([kills] : un boss en compte plusieurs).
     * Rien à dépenser ; il s'arrête au niveau de son monde.
     */
    fun addPetXp(world: Int, kills: Double) {
        val s = state
        var level = s.pets[world]
        if (level <= 0) return
        val cap = RpgRules.petCap(s, world)
        if (level >= cap) return
        var xp = s.petXps[world] + kills
        val from = level
        while (level < cap && xp >= RpgRules.petKills(level)) { xp -= RpgRules.petKills(level); level++ }
        s.petXps[world] = if (level >= cap) 0.0 else xp
        if (level != from) { s.pets[world] = level; refresh() }
    }

    /**
     * Dégâts par seconde des coups des deux héros, pouvoirs compris : second coup, monstre affaibli (le dernier
     * tiers du combat), éclair des critiques, fureur ([fury] : sa part moyenne sur le combat, de 0 à 1).
     */
    private fun strikeDps(fury: Double): Double =
        stats.dps() * (1.0 + stats.power(RpgPower.DOUBLE)) * (1.0 + stats.power(RpgPower.EXECUTE) * EXECUTE_BELOW) *
            (1.0 + stats.power(RpgPower.FURY) * fury) + stats.attack * stats.speed * stats.crit * stats.power(RpgPower.SHOCK)

    /** Avec la foudre et la brûlure, qui ne volent pas de vie. */
    private fun heroDps(fury: Double): Double =
        strikeDps(fury) + stats.attack * (stats.power(RpgPower.STORM) / STORM_EVERY + stats.power(RpgPower.BURN))

    /** La part moyenne de la fureur sur un combat de [seconds] : elle monte de 0 à 1 en [FURY_TIME], puis reste pleine. */
    private fun furyOver(seconds: Double): Double =
        if (seconds <= 0.0) 0.0 else if (seconds <= FURY_TIME) seconds / (2.0 * FURY_TIME) else 1.0 - FURY_TIME / (2.0 * seconds)

    /** Dégâts par seconde de toute l'équipe. */
    fun teamDps(fury: Double = 0.5): Double {
        val s = state
        // Les pouvoirs qui frappent : second coup, monstre affaibli (le dernier tiers du combat), foudre.
        var total = heroDps(fury)
        for (a in RpgAlly.ALL) {
            if (s.allies[a.ordinal] <= 0 || a.heals) continue
            total += stats.dps() * a.power * RpgRules.allyScale(a, s.allies[a.ordinal]) / a.interval * (1.0 + stats.power(RpgPower.COMMANDER))
        }
        return total
    }

    /** Un coup du compagnon [ally] s'il était au niveau [level] (sans le hasard ni le bestiaire), pour sa fiche. */
    fun allyHit(ally: RpgAlly, level: Int): Double =
        stats.dps() * ally.power * RpgRules.allyScale(ally, level) * (1.0 + stats.power(RpgPower.COMMANDER))

    /** Un soin du compagnon [ally] (le prêtre) au niveau [level]. */
    fun allyHeal(ally: RpgAlly, level: Int): Double = stats.hp * ally.power * RpgRules.allyScale(ally, level)

    /** Vie rendue au héros par seconde de combat. */
    private fun healRate(): Double {
        val s = state
        var total = 0.0
        for (a in RpgAlly.ALL) {
            if (s.allies[a.ordinal] <= 0 || !a.heals) continue
            total += stats.hp * a.power * RpgRules.allyScale(a, s.allies[a.ordinal]) / a.interval
        }
        return total + stats.hp * stats.power(RpgPower.REGROWTH)
    }

    // ── Hors ligne ────────────────────────────────────────────────────────────────────────────

    /** La vie d'un monstre telle que le hors ligne la compte : bestiaire et fauchage ([RpgPower.HARVEST]) déduits. */
    private fun foeLife(floor: Int, wave: Int): Double =
        RpgRules.foeHp(state.depth(floor), wave, RpgRules.foeAt(floor, wave)) / hunted(RpgRules.beast(state.world, floor, wave, false, state.bossTurn)) *
            (if (wave >= RpgRules.WAVES) 1.0 else 1.0 - 0.5 * stats.power(RpgPower.HARVEST))

    /** La durée d'un combat ; [fury] : la part de la fureur qu'on y compte. */
    private fun fightTime(floor: Int, wave: Int, fury: Double): Double =
        FIRST_STRIKE + foeLife(floor, wave) / (teamDps(fury) *
            if (wave >= RpgRules.WAVES) 1.0 + stats.power(RpgPower.SLAYER) else 1.0)

    /** La fureur d'un combat dépend de sa durée, qui dépend d'elle : une durée sans elle donne sa part, et la part la durée. */
    private fun furyAt(floor: Int, wave: Int): Double =
        if (stats.has(RpgPower.FURY)) furyOver(fightTime(floor, wave, 0.0)) else 0.0

    private fun fightTime(floor: Int, wave: Int): Double = fightTime(floor, wave, furyAt(floor, wave))

    /** Vie perdue pendant un combat : pouvoirs de défense, soins et vol de vie (sur les seuls coups des héros) déduits. */
    private fun fightCost(floor: Int, wave: Int): Double {
        val f = RpgRules.foeAt(floor, wave)
        val depth = state.depth(floor)
        val boss = wave >= RpgRules.WAVES
        val perSecond = RpgRules.damageTaken(RpgRules.foeAttack(depth, wave, f), stats.defense) *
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
        val floor0 = s.floor; val level0 = s.level
        var kills = 0L; var gold = 0.0; var drops = 0.0; var bosses = 0
        // L'absence se compte par formule, sans étage spécial : les zombies ne viennent que sous les yeux du joueur.
        s.zombie = false
        refresh()
        while (s.floor > 1 && !sustains(s.floor)) s.floor--

        fun reward(floor: Int, wave: Int, times: Double) {
            val f = RpgRules.foeAt(floor, wave)
            gold += RpgRules.goldFor(s.depth(floor), f) * (1.0 + stats.gold) * times
            addXp(RpgRules.xpFor(s.world, floor, f) * times * (1.0 + stats.power(RpgPower.SCHOLAR)))
            addPetXp(s.world, (if (wave >= RpgRules.WAVES) RpgRules.PET_BOSS_KILLS else RpgRules.COMMON_HP) * times)
            // Le bestiaire compte aussi ce qui est battu pendant l'absence (sans aura : elles ne viennent que sous les yeux du joueur).
            // Ses dessins sortent autant les uns que les autres : chacun en reçoit sa part.
            val beast = RpgRules.beast(s.world, floor, wave, false, s.bossTurn)
            val n = RpgRules.drawings(beast)
            val total = times.toLong()
            for (d in 0 until n) s.addKills(beast, d, total / n + if (d < total % n) 1 else 0)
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
            bossDone()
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
        s.tally.awayTime += away; s.tally.worldTime[s.world] += away
        s.kills += kills; s.tally.kills += kills
        s.bossKills += bosses
        s.ore += (((kills - bosses) * RpgRules.ORE_CHANCE + bosses * RpgRules.BOSS_ORE) * (1.0 + stats.ore)).toInt() + (kills * stats.power(RpgPower.PROSPECT)).toInt()
        if (s.foodOpen) s.food += RpgRules.foodLot(s, (kills - bosses) * RpgRules.FOOD_CHANCE + bosses * RpgRules.BOSS_FOOD)
        // Le familier du monde : donné à coup sûr à partir d'un certain étage, sinon une chance par boss battu.
        if (bosses > 0 && s.pets[s.world] == 0 && (s.floor > RpgRules.PET_FLOOR || s.random() < 1.0 - Math.pow(1.0 - RpgRules.PET_CHANCE, bosses.toDouble())))
            findPet(s.world)
        // Les boules à paysage : autant qu'en laisseraient ces monstres (la part qui reste se joue aux dés).
        val globes = (kills - bosses) * RpgRules.GLOBE_CHANCE + bosses * RpgRules.GLOBE_BOSS
        val found = globes.toInt() + if (s.random() < globes % 1.0) 1 else 0
        val have = s.globesIn[s.world]
        s.globesIn[s.world] = minOf(have + found, maxOf(have, RpgRules.skinsLeft(s, s.world)))
        // Les pierres runiques des boss battus (les zombies, qui en laissent toujours, ne viennent pas pendant l'absence).
        for (i in 0 until bosses) if (s.random() < RpgRules.RUNE_BOSS) { s.runes[RpgRules.rollRune(s, rich = false)]++; s.tally.runes++ }
        // Le butin : les premières pièces sont vraiment tirées, le reste est compté comme démonté.
        var kept = 0; var best = -1
        // Un boss sur deux laisse une pièce ; celles en plus des boss ([RpgPower.GREED]) comptent aussi pendant l'absence.
        val bossPieces = (bosses * (RpgRules.BOSS_DROP + stats.power(RpgPower.GREED))).toInt()
        val rolled = min(drops + bossPieces, MAX_OFFLINE_ROLLS.toDouble()).toInt()
        for (i in 0 until rolled) {
            val item = RpgRules.rollItem(s, s.depth(), i < bossPieces, stats.find, catalog = catalog)
            if (receive(item)) { kept++; if (item.rarity.ordinal > best) best = item.rarity.ordinal }
        }
        val rest = (drops + bossPieces - rolled).toInt().coerceAtLeast(0)
        // Comptées comme tombées puis démontées.
        s.tally.items[RpgRarity.COMMON.ordinal] += rest; s.tally.scrapped += rest
        s.ore += rest * RpgRarity.COMMON.ore
        s.dust += rest * RpgRarity.COMMON.dust
        s.wave = 1; s.pushing = true; s.farmWaves = 0
        refresh()
        heroHp = stats.hp
        events.clear()
        aura = 0
        mimic = false; caught = false
        carry = 0.0; harvest = false
        enter(Phase.WALK)
        return RpgReport(min(seconds, RpgRules.OFFLINE_CAP), kills, gold, (s.floor - floor0).coerceAtLeast(0), s.level - level0, kept, best)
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
        const val MAX_OFFLINE_ROLLS = 40
        /** Une pièce est « meilleure » si elle fait monter la note de l'équipe d'au moins 1 %, sans affaiblir le combat. */
        const val BETTER = 1.01
        /** Ce que la force au combat peut perdre au plus quand une pièce est dite meilleure (0,5 %). */
        const val FIGHT_KEEP = 0.995
    }
}
