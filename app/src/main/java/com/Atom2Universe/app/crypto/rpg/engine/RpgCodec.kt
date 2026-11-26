package com.Atom2Universe.app.crypto.rpg.engine

/** La sauvegarde : un texte d'une ligne par valeur, une ligne par pièce. Illisible ou d'une autre version : partie neuve. */
object RpgCodec {
    // 7 (25/11/2026) : nouveau butin, partie neuve (sa demande).
    private const val VERSION = 7

    fun write(s: RpgState): String = buildString {
        line("v", VERSION)
        line("gold", s.gold); line("dust", s.dust)
        line("levels", s.levels.joinToString(",")); line("xps", s.xps.joinToString(","))
        line("world", s.world)
        line("floors", s.floors.joinToString(",")); line("waves", s.waves.joinToString(","))
        line("maxFloors", s.maxFloors.joinToString(",")); line("farms", s.farms.joinToString(","))
        line("pushings", s.pushings.joinToString(",") { if (it) "1" else "0" })
        line("zombies", s.zombies.joinToString(",") { if (it) "1" else "0" })
        line("critters", s.critters.joinToString(",") { if (it) "1" else "0" })
        line("hordes", s.hordes.joinToString(",") { if (it) "1" else "0" })
        line("bossTurns", s.bossTurns.joinToString(",")); line("bossLosts", s.bossLosts.joinToString(","))
        line("ore", s.ore); line("food", s.food); line("runes", s.runes.joinToString(",")); line("scrolls", s.scrolls)
        line("skins", s.skins.joinToString(",")); line("skinNow", s.skinNow); line("skinTurns", s.skinTurns.joinToString(","))
        line("skinTime", s.skinTime); line("globes", s.globesIn.joinToString(","))
        line("forges", s.forges.joinToString(",")); line("pities", s.pities.joinToString(","))
        line("forgesHer", s.forgesHer.joinToString(",")); line("pitiesHer", s.pitiesHer.joinToString(","))
        line("allies", s.allies.joinToString(",")); line("pets", s.pets.joinToString(",")); line("petXps", s.petXps.joinToString(","))
        line("auto", s.autoDismantle); line("dmgText", if (s.damageText) 1 else 0); line("lootText", if (s.lootText) 1 else 0)
        line("climbLow", if (s.climbLow) 1 else 0); line("oneIcon", if (s.oneIcon) 1 else 0); line("oneHero", if (s.oneHero) 1 else 0); line("tapColors", s.tapColors)
        line("bossKills", s.bossKills); line("bestRarity", s.bestRarity)
        line("kills", s.kills); line("nextId", s.nextId); line("bagSeen", s.bagSeen); line("rng", s.rng); line("lastSeen", s.lastSeen)
        line("lead", s.lead); line("heroSkin", s.heroSkin.joinToString(",")); line("helmShown", s.helmShown.joinToString(",") { if (it) "1" else "0" }); line("legs", s.legs); line("capeShown", s.capeShown.joinToString(",") { if (it) "1" else "0" }); line("lantern", if (s.lantern) 1 else 0)
        line("petCoat", s.petCoat.joinToString(",")); line("allyLook", s.allyLook.joinToString(","))
        line("allyActShown", s.allyActShown.joinToString(",") { if (it) "1" else "0" })
        line("allyHidden", s.allyHidden.joinToString(",") { if (it) "1" else "0" })
        line("petHidden", s.petHidden.joinToString(",") { if (it) "1" else "0" })
        line("hair", s.hair.joinToString(",")); line("hairColor", s.hairColor.joinToString(","))
        line("slain", s.slain.joinToString(",")); line("auraSlain", s.auraSlain.joinToString(","))
        // Les autres dessins : presque tous à zéro, seules les cases comptées sont écrites (case:compte).
        line("slainAlt", s.slainAlt.indices.filter { s.slainAlt[it] > 0 }.joinToString(",") { "$it:${s.slainAlt[it]}" })
        line("auraSlainAlt", s.auraSlainAlt.indices.filter { s.auraSlainAlt[it] > 0 }.joinToString(",") { "$it:${s.auraSlainAlt[it]}" })
        line("found", s.found.joinToString(",") { w -> w.joinToString(",") { it.joinToString(",") } })
        line("spots", s.spotSet.indices.joinToString(",") { if (s.spotSet[it]) "${s.spotBack[it]}:${s.spotUp[it]}" else "" })
        line("spotOrder", s.spotOrder.joinToString(",")); line("heroShift", s.heroShift); line("heroAfter", s.heroAfter)
        line("chestEpic", s.chestEpic.joinToString(",")); line("chestLegend", s.chestLegend.joinToString(",")); line("chests", s.chests)
        line("chestAim", s.chestAim.joinToString(",") { if (it) "1" else "0" })
        line("chestIn", s.chestIn)
        line("tally", s.tally.write())
        for (item in s.equipped) if (item != null) line("E", item(item))
        for (item in s.equippedHer) if (item != null) line("F", item(item))
        for (item in s.bag) line("B", item(item))
    }

    private fun StringBuilder.line(key: String, value: Any) { append(key).append('=').append(value).append('\n') }

    private fun item(i: RpgItem): String = buildString {
        append(i.id).append(',').append(i.slot.ordinal).append(',').append(i.rarity.ordinal).append(',')
        append(i.level).append(',').append(i.model)
        for (k in i.bonusStats.indices) append(',').append(i.bonusStats[k]).append(':').append(i.bonusValues[k])
        if (i.power >= 0) append(",p=").append(i.power)
        if (i.power2 >= 0) append(",q=").append(i.power2)
        if (i.rerolls > 0) append(",r=").append(i.rerolls)
        append(",w=").append(i.world)
        if (i.favorite) append(",fav")
    }

    fun read(text: String?): RpgState {
        if (text.isNullOrEmpty()) return RpgState()
        return try { parse(text) } catch (_: RuntimeException) { RpgState() }
    }

    private fun parse(text: String): RpgState {
        val s = RpgState()
        var version = 0
        for (raw in text.lineSequence()) {
            val cut = raw.indexOf('=')
            if (cut <= 0) continue
            val key = raw.substring(0, cut); val v = raw.substring(cut + 1)
            when (key) {
                "v" -> version = v.toInt()
                "gold" -> s.gold = v.toDouble(); "dust" -> s.dust = v.toInt()
                "levels" -> ints(v, s.levels, 0, Int.MAX_VALUE)
                "xps" -> v.split(',').forEachIndexed { i, x -> if (i < s.xps.size) s.xps[i] = x.toDouble().coerceAtLeast(0.0) }
                "world" -> s.world = v.toInt().coerceIn(0, RpgWorld.ALL.size - 1)
                "floors" -> ints(v, s.floors, 1, Int.MAX_VALUE); "waves" -> ints(v, s.waves, 1, RpgRules.WAVES)
                "maxFloors" -> ints(v, s.maxFloors, 1, Int.MAX_VALUE); "farms" -> ints(v, s.farms, 0, Int.MAX_VALUE)
                "pushings" -> v.split(',').forEachIndexed { i, x -> if (i < s.pushings.size) s.pushings[i] = x == "1" }
                "zombies" -> v.split(',').forEachIndexed { i, x -> if (i < s.zombies.size) s.zombies[i] = x == "1" }
                "critters" -> v.split(',').forEachIndexed { i, x -> if (i < s.critters.size) s.critters[i] = x == "1" }
                "hordes" -> v.split(',').forEachIndexed { i, x -> if (i < s.hordes.size) s.hordes[i] = x == "1" }
                "bossTurns" -> ints(v, s.bossTurns, 0, Int.MAX_VALUE)
                "bossLosts" -> ints(v, s.bossLosts, 0, Int.MAX_VALUE)
                "ore" -> s.ore = v.toInt().coerceAtLeast(0); "food" -> s.food = v.toInt().coerceAtLeast(0)
                "runes" -> ints(v, s.runes, 0, Int.MAX_VALUE)
                "scrolls" -> s.scrolls = v.toInt().coerceAtLeast(0)
                // Les décors gagnés se retrouvent par leur clé : un décor ajouté plus tard ne décale rien.
                "skins" -> v.split(',').forEach { if (it in RpgSkins.KEYS) s.skins += it }
                "skinNow" -> s.skinNow = v
                "skinTurns" -> { s.skinTurns.clear(); v.split(',').forEach { if (it == RpgRules.SKIN_WORLD || it in RpgSkins.KEYS) s.skinTurns += it } }
                "skinTime" -> s.skinTime = v.toDouble().coerceAtLeast(0.0)
                "globes" -> ints(v, s.globesIn, 0, Int.MAX_VALUE)
                "forges" -> ints(v, s.forges, 0, Int.MAX_VALUE); "pities" -> ints(v, s.pities, 0, 100)
                "forgesHer" -> ints(v, s.forgesHer, 0, Int.MAX_VALUE); "pitiesHer" -> ints(v, s.pitiesHer, 0, 100)
                "allies" -> ints(v, s.allies, 0, Int.MAX_VALUE); "pets" -> ints(v, s.pets, 0, Int.MAX_VALUE)
                "petXps" -> v.split(',').forEachIndexed { i, x -> if (i < s.petXps.size) s.petXps[i] = x.toDouble().coerceAtLeast(0.0) }
                "auto" -> s.autoDismantle = v.toInt()
                "dmgText" -> s.damageText = v == "1"
                "lootText" -> s.lootText = v == "1"
                "climbLow" -> s.climbLow = v == "1"
                "oneIcon" -> s.oneIcon = v == "1"
                "oneHero" -> s.oneHero = v == "1"
                "tapColors" -> s.tapColors = v.toLong()
                "bossKills" -> s.bossKills = v.toLong().coerceAtLeast(0L)
                "bestRarity" -> s.bestRarity = v.toInt().coerceIn(0, RpgRarity.ALL.size - 1)
                "kills" -> s.kills = v.toLong(); "nextId" -> s.nextId = v.toLong(); "bagSeen" -> s.bagSeen = v.toLong()
                "rng" -> s.rng = v.toLong().let { if (it == 0L) 1L else it }; "lastSeen" -> s.lastSeen = v.toLong()
                "lead" -> s.lead = v.toInt().coerceIn(0, 1)
                "heroSkin" -> ints(v, s.heroSkin, 0, 2)
                "helmShown" -> v.split(',').forEachIndexed { i, x -> if (i < s.helmShown.size) s.helmShown[i] = x != "0" }
                "legs" -> s.legs = v.toIntOrNull()?.coerceIn(0, 2) ?: 0
                "capeShown" -> v.split(',').forEachIndexed { i, x -> if (i < s.capeShown.size) s.capeShown[i] = x != "0" }
                "lantern" -> s.lantern = v != "0"
                "petCoat" -> ints(v, s.petCoat, 0, Int.MAX_VALUE)
                "allyLook" -> ints(v, s.allyLook, 0, Int.MAX_VALUE)
                "allyActShown" -> v.split(',').forEachIndexed { i, x -> if (i < s.allyActShown.size) s.allyActShown[i] = x != "0" }
                "allyHidden" -> v.split(',').forEachIndexed { i, x -> if (i < s.allyHidden.size) s.allyHidden[i] = x == "1" }
                "petHidden" -> v.split(',').forEachIndexed { i, x -> if (i < s.petHidden.size) s.petHidden[i] = x == "1" }
                "hair" -> ints(v, s.hair, 0, 99); "hairColor" -> ints(v, s.hairColor, 0, 99)
                "heroShift" -> s.heroShift = v.toInt()
                "heroAfter" -> s.heroAfter = v.toInt().coerceIn(0, s.spotOrder.size)
                "chestEpic" -> ints(v, s.chestEpic, 0, RpgRules.CHEST_EPIC); "chestLegend" -> ints(v, s.chestLegend, 0, RpgRules.CHEST_LEGEND)
                "chests" -> s.chests = v.toLong().coerceAtLeast(0L)
                "chestAim" -> {
                    v.split(',').forEachIndexed { i, x -> if (i < s.chestAim.size) s.chestAim[i] = x != "0" }
                    if (s.chestAim.none { it }) s.chestAim.fill(true)
                }
                "tally" -> s.tally.read(v)
                "chestIn" -> s.chestIn = v.toFloat().coerceIn(0f, RpgRules.MIMIC_MAX)
                "found" -> v.split(',').forEachIndexed { i, x ->
                    val per = RpgSlot.ALL.size * RpgRarity.ALL.size
                    if (i < RpgWorld.ALL.size * per) s.found[i / per][i % per / RpgRarity.ALL.size][i % RpgRarity.ALL.size] = x.toLong()
                }
                "slain" -> v.split(',').forEachIndexed { i, x -> if (i < s.slain.size) s.slain[i] = x.toLong().coerceAtLeast(0L) }
                "auraSlain" -> v.split(',').forEachIndexed { i, x -> if (i < s.auraSlain.size) s.auraSlain[i] = x.toLong().coerceAtLeast(0L) }
                "slainAlt", "auraSlainAlt" -> {
                    val into = if (key == "slainAlt") s.slainAlt else s.auraSlainAlt
                    for (x in v.split(',')) if (':' in x) {
                        val i = x.substringBefore(':').toInt()
                        if (i in into.indices) into[i] = x.substringAfter(':').toLong().coerceAtLeast(0L)
                    }
                }
                "spots" -> v.split(',').forEachIndexed { i, x ->
                    if (i < s.spotSet.size && ':' in x) {
                        s.spotBack[i] = x.substringBefore(':').toInt(); s.spotUp[i] = x.substringAfter(':').toInt(); s.spotSet[i] = true
                    }
                }
                // L'ordre n'est gardé que s'il nomme bien chacun une fois.
                "spotOrder" -> v.split(',').map { it.toInt() }.let { o ->
                    if (o.sorted() == s.spotOrder.indices.toList()) for (i in o.indices) s.spotOrder[i] = o[i]
                }
                "E" -> parseItem(v).let { s.equipped[it.slot.ordinal] = it }
                "F" -> parseItem(v).let { s.equippedHer[it.slot.ordinal] = it }
                "B" -> s.bag.add(parseItem(v))
            }
        }
        return if (version == VERSION) s else RpgState()
    }

    private fun ints(v: String, out: IntArray, low: Int, high: Int) {
        v.split(',').forEachIndexed { i, x -> if (i < out.size) out[i] = x.toInt().coerceIn(low, high) }
    }

    private fun parseItem(v: String): RpgItem {
        val p = v.split(',')
        // Après les cinq champs fixes : les bonus (« stat:valeur »), puis le pouvoir (« p= ») et les refontes (« r= »).
        val bonuses = p.drop(5).filter { ':' in it }
        val stats = IntArray(bonuses.size); val values = DoubleArray(bonuses.size)
        for (k in bonuses.indices) {
            val pair = bonuses[k].split(':')
            stats[k] = pair[0].toInt().coerceIn(0, RpgAffix.ALL.size - 1); values[k] = pair[1].toDouble()
        }
        val power = p.firstOrNull { it.startsWith("p=") }?.substring(2)?.toInt()?.coerceIn(-1, RpgPower.ALL.size - 1) ?: -1
        val power2 = p.firstOrNull { it.startsWith("q=") }?.substring(2)?.toInt()?.coerceIn(-1, RpgPower.ALL.size - 1) ?: -1
        val rerolls = p.firstOrNull { it.startsWith("r=") }?.substring(2)?.toInt()?.coerceAtLeast(0) ?: 0
        val level = p[3].toInt().coerceAtLeast(1)
        // Une pièce d'avant les mondes à dessins : son monde se devine à sa profondeur.
        val world = (p.firstOrNull { it.startsWith("w=") }?.substring(2)?.toInt() ?: ((level - 1) / RpgWorld.STEP)).coerceIn(0, RpgWorld.ALL.size - 1)
        return RpgItem(p[0].toLong(), RpgSlot.ALL[p[1].toInt()], RpgRarity.ALL[p[2].toInt()], level,
            p[4].toInt().coerceIn(0, RpgRules.MODELS - 1), stats, values, power, rerolls, world, "fav" in p, power2)
    }
}
