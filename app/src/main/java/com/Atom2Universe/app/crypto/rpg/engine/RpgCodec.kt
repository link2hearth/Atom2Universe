package com.Atom2Universe.app.crypto.rpg.engine

/** La sauvegarde : un texte d'une ligne par valeur, une ligne par pièce. Illisible ou d'une autre version : partie neuve. */
object RpgCodec {
    // 7 (25/11/2026) : nouveau butin, partie neuve (sa demande). 8 (27/11/2026) : un héros, un monde, partie neuve.
    // 9 (27/11/2026) : les découvertes (la partie commence avec trois monstres et un boss), partie neuve.
    private const val VERSION = 9

    fun write(s: RpgState): String = buildString {
        line("v", VERSION)
        line("gold", s.gold); line("dust", s.dust)
        line("floor", s.floor); line("wave", s.wave); line("maxFloor", s.maxFloor); line("farm", s.farmWaves)
        line("pushing", if (s.pushing) 1 else 0)
        line("zombie", if (s.zombie) 1 else 0); line("critter", if (s.critter) 1 else 0); line("horde", if (s.horde) 1 else 0)
        line("bossLost", s.bossLost)
        line("ore", s.ore); line("runes", s.runes.joinToString(",")); line("scrolls", s.scrolls)
        line("shards", s.shards.joinToString(","))
        line("skins", s.skins.joinToString(",")); line("skinNow", s.skinNow); line("skinTurns", s.skinTurns.joinToString(","))
        line("skinTime", s.skinTime); line("skinMinutes", s.skinMinutes); line("globes", s.globes)
        line("forges", s.forges.joinToString(",")); line("pities", s.pities.joinToString(","))
        line("auto", s.autoDismantle); line("autoTier", s.dismantleTier); line("dmgText", if (s.damageText) 1 else 0); line("lootText", if (s.lootText) 1 else 0)
        line("climbLow", if (s.climbLow) 1 else 0); line("oneIcon", if (s.oneIcon) 1 else 0); line("tapColors", s.tapColors); line("tapOwned", s.tapOwned)
        line("tapShape", s.tapShape); line("tapShapesOwned", s.tapShapesOwned)
        line("bossKills", s.bossKills); line("bestRarity", s.bestRarity)
        line("kills", s.kills); line("nextId", s.nextId); line("bagSeen", s.bagSeen); line("rng", s.rng); line("lastSeen", s.lastSeen)
        line("sex", s.sex); line("heroSkin", s.heroSkin.joinToString(",")); line("helmShown", s.helmShown.joinToString(",") { if (it) "1" else "0" }); line("legs", s.legs); line("capeShown", s.capeShown.joinToString(",") { if (it) "1" else "0" })
        line("hair", s.hair.joinToString(",")); line("hairColor", s.hairColor.joinToString(","))
        line("slain", s.slain.joinToString(",")); line("auraSlain", s.auraSlain.joinToString(","))
        // Les autres dessins : presque tous à zéro, seules les cases comptées sont écrites (case:compte).
        line("slainAlt", s.slainAlt.indices.filter { s.slainAlt[it] > 0 }.joinToString(",") { "$it:${s.slainAlt[it]}" })
        line("auraSlainAlt", s.auraSlainAlt.indices.filter { s.auraSlainAlt[it] > 0 }.joinToString(",") { "$it:${s.auraSlainAlt[it]}" })
        line("found", s.found.joinToString(",") { w -> w.joinToString(",") { it.joinToString(",") } })
        // Les découvertes, par leur clé ([RpgFinds.key]) : un monstre ajouté plus tard ne décale rien.
        line("finds", s.finds.joinToString(",") { RpgFinds.key(it) })
        line("findNew", s.findNew.joinToString(",") { RpgFinds.key(it) })
        line("findFresh", s.findFresh.joinToString(",") { RpgFinds.key(it) })
        line("findDone", s.findDone.joinToString(",")); line("worldsOpen", s.worldsOpen.joinToString(","))
        line("pals", s.pals.joinToString(",")); line("palSkins", s.palSkins.joinToString(","))
        line("palWear", s.palWear.entries.joinToString(",") { it.key + ":" + it.value }); line("palNew", s.palNew.joinToString(","))
        line("palDone", s.palDone); line("eggs", s.eggs)
        line("palHidden", s.palHidden.joinToString(","))
        line("heroAfter", s.heroAfter); line("heroShift", s.heroShift); line("lantern", if (s.lantern) 1 else 0)
        line("palQuiet", s.palQuiet.joinToString(","))
        line("palSpots", s.palSpots.entries.joinToString(",") { it.key + ":" + it.value[0] + ":" + it.value[1] })
        line("chestEpic", s.chestEpic.joinToString(",")); line("chestLegend", s.chestLegend.joinToString(",")); line("chests", s.chests)
        line("chestAim", s.chestAim.joinToString(",") { if (it) "1" else "0" })
        line("chestIn", s.chestIn)
        line("tally", s.tally.write())
        for (item in s.equipped) if (item != null) line("E", item(item))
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
                "gold" -> s.gold = v.toDouble(); "dust" -> s.dust = v.toDouble()
                "floor" -> s.floor = v.toInt().coerceAtLeast(1); "wave" -> s.wave = v.toInt().coerceIn(1, RpgRules.WAVES)
                "maxFloor" -> s.maxFloor = v.toInt().coerceAtLeast(1); "farm" -> s.farmWaves = v.toInt().coerceAtLeast(0)
                "pushing" -> s.pushing = v == "1"
                "zombie" -> s.zombie = v == "1"; "critter" -> s.critter = v == "1"; "horde" -> s.horde = v == "1"
                "bossLost" -> s.bossLost = v.toInt().coerceAtLeast(0)
                "ore" -> s.ore = v.toDouble().coerceAtLeast(0.0)
                "runes" -> ints(v, s.runes, 0, Int.MAX_VALUE)
                "scrolls" -> s.scrolls = v.toInt().coerceAtLeast(0)
                "shards" -> ints(v, s.shards, 0, Int.MAX_VALUE)
                // Les décors gagnés se retrouvent par leur clé : un décor ajouté plus tard ne décale rien.
                "skins" -> v.split(',').forEach { if (it in RpgSkins.KEYS) s.skins += it }
                "skinNow" -> s.skinNow = v
                "skinTurns" -> { s.skinTurns.clear(); v.split(',').forEach { if (it == RpgRules.SKIN_WORLD || it in RpgSkins.KEYS) s.skinTurns += it } }
                "skinTime" -> s.skinTime = v.toDouble().coerceAtLeast(0.0)
                "skinMinutes" -> s.skinMinutes = v.toInt().takeIf { it in RpgRules.SKIN_MINUTES } ?: 20
                "globes" -> s.globes = v.toInt().coerceAtLeast(0)
                "forges" -> ints(v, s.forges, 0, Int.MAX_VALUE); "pities" -> ints(v, s.pities, 0, 100)
                "auto" -> s.autoDismantle = v.toInt()
                "autoTier" -> s.dismantleTier = v.toInt().coerceIn(0, 2)
                "dmgText" -> s.damageText = v == "1"
                "lootText" -> s.lootText = v == "1"
                "climbLow" -> s.climbLow = v == "1"
                "oneIcon" -> s.oneIcon = v == "1"
                "tapColors" -> s.tapColors = v.toLong()
                "tapOwned" -> s.tapOwned = v.toLong() or 1L
                "tapShape" -> s.tapShape = v.toInt().coerceIn(-1, RpgRules.TAP_SHAPES - 1)  // -1 : au hasard
                "tapShapesOwned" -> s.tapShapesOwned = v.toLong() or 1L
                "bossKills" -> s.bossKills = v.toLong().coerceAtLeast(0L)
                "bestRarity" -> s.bestRarity = v.toInt().coerceIn(0, RpgRarity.ALL.size - 1)
                "kills" -> s.kills = v.toLong(); "nextId" -> s.nextId = v.toLong(); "bagSeen" -> s.bagSeen = v.toLong()
                "rng" -> s.rng = v.toLong().let { if (it == 0L) 1L else it }; "lastSeen" -> s.lastSeen = v.toLong()
                "sex" -> s.sex = v.toInt().coerceIn(0, 1)
                "heroSkin" -> ints(v, s.heroSkin, 0, 9)
                "helmShown" -> v.split(',').forEachIndexed { i, x -> if (i < s.helmShown.size) s.helmShown[i] = x != "0" }
                "legs" -> s.legs = v.toIntOrNull()?.coerceIn(0, 2) ?: 0
                "capeShown" -> v.split(',').forEachIndexed { i, x -> if (i < s.capeShown.size) s.capeShown[i] = x != "0" }
                "hair" -> ints(v, s.hair, 0, 99); "hairColor" -> ints(v, s.hairColor, 0, 99)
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
                "finds", "findNew", "findFresh" -> {
                    val into: MutableCollection<Int> = when (key) { "finds" -> s.finds; "findNew" -> s.findNew; else -> s.findFresh }
                    for (x in v.split(',')) RpgFinds.parse(x).let { if (it >= 0 && it !in into) into += it }
                }
                "findDone" -> ints(v, s.findDone, 0, Int.MAX_VALUE)
                "worldsOpen" -> for (x in v.split(',')) x.toIntOrNull()?.let { if (it in 0 until RpgRules.FOE_WORLDS && it !in s.worldsOpen) s.worldsOpen += it }
                "pals" -> for (x in v.split(',')) if (RpgPals.of(x) != null) s.pals += x
                "palSkins" -> for (x in v.split(',')) if (RpgPals.ofSkin(x) != null) s.palSkins += x
                "palNew" -> for (x in v.split(',')) if (RpgPals.ofSkin(x) != null) s.palNew += x
                "palWear" -> for (x in v.split(',')) {
                    val k = x.substringBefore(':'); val skin = x.substringAfter(':', "")
                    if (RpgPals.ofSkin(skin)?.key == k) s.palWear[k] = skin
                }
                "palDone" -> s.palDone = v.toIntOrNull()?.coerceAtLeast(0) ?: 0
                "eggs" -> s.eggs = v.toIntOrNull()?.coerceAtLeast(0) ?: 0
                "palHidden" -> for (x in v.split(',')) if (RpgPals.of(x) != null) s.palHidden += x
                "palQuiet" -> for (x in v.split(',')) if (RpgPals.of(x) != null) s.palQuiet += x
                "heroAfter" -> s.heroAfter = v.toIntOrNull()?.coerceAtLeast(0) ?: 0
                "heroShift" -> s.heroShift = v.toIntOrNull() ?: 0
                "lantern" -> s.lantern = v != "0"
                "palSpots" -> for (x in v.split(',')) {
                    val p = x.split(':')
                    if (p.size == 3 && RpgPals.of(p[0]) != null) {
                        val back = p[1].toIntOrNull(); val up = p[2].toIntOrNull()
                        if (back != null && up != null) s.palSpots[p[0]] = intArrayOf(back, up)
                    }
                }
                "E" -> parseItem(v).let { s.equipped[it.slot.ordinal] = it }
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
        val world = (p.firstOrNull { it.startsWith("w=") }?.substring(2)?.toInt() ?: 0).coerceIn(0, RpgWorld.ALL.size - 1)
        return RpgItem(p[0].toLong(), RpgSlot.ALL[p[1].toInt()], RpgRarity.ALL[p[2].toInt()], level,
            p[4].toInt().coerceIn(0, RpgRules.MODELS - 1), stats, values, power, rerolls, world, "fav" in p, power2)
    }
}
