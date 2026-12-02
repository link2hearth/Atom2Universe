package com.Atom2Universe.app.games

import android.content.Context
import com.Atom2Universe.app.R
import com.Atom2Universe.app.crypto.MainClickerActivity
import com.Atom2Universe.app.games.blackjack.BlackjackActivity
import com.Atom2Universe.app.games.roulette.RouletteActivity
import com.Atom2Universe.app.games.theline.TheLineActivity
import com.Atom2Universe.app.games.sokoban.SokobanActivity
import com.Atom2Universe.app.games.chess.ChessActivity
import com.Atom2Universe.app.games.draughts.DraughtsActivity
import com.Atom2Universe.app.games.othello.OthelloActivity
import com.Atom2Universe.app.games.flappycat.FlappyCatActivity
import com.Atom2Universe.app.games.hotpotato.HotPotatoActivity
import com.Atom2Universe.app.games.link.LinkActivity
import com.Atom2Universe.app.games.spacefight.SpaceFightActivity
import com.Atom2Universe.app.games.wavesurf.WaveSurfActivity
import com.Atom2Universe.app.games.motocross.MotocrossActivity
import com.Atom2Universe.app.games.toyboxracers.ToyboxRacersActivity
import com.Atom2Universe.app.games.hexrunner.HexRunnerActivity
import com.Atom2Universe.app.games.cosmorun.CosmoRunActivity
import com.Atom2Universe.app.games.caves.CaveWorldMenuActivity
import com.Atom2Universe.app.games.escapelabyrinth.EscapeLabyrinthActivity
import com.Atom2Universe.app.games.memory.MemoryActivity
import com.Atom2Universe.app.games.circles.CirclesActivity
import com.Atom2Universe.app.games.orbite.OrbiteActivity
import com.Atom2Universe.app.games.pipetap.PipeTapActivity
import com.Atom2Universe.app.games.starbridges.StarBridgesActivity
import com.Atom2Universe.app.games.colorstack.ColorStackMenuActivity
import com.Atom2Universe.app.games.game2048.Game2048Activity
import com.Atom2Universe.app.games.particules.ParticulesActivity
import com.Atom2Universe.app.games.roguelike.RoguelikeActivity
import com.Atom2Universe.app.games.balance.BalanceMenuActivity
import com.Atom2Universe.app.games.trebuchet.TrebuchetActivity
import com.Atom2Universe.app.games.bigger.BiggerActivity
import com.Atom2Universe.app.games.enamel.RicochetMenuActivity
import com.Atom2Universe.app.games.match3.Match3Activity
import com.Atom2Universe.app.games.survivor.SurvivorActivity
import com.Atom2Universe.app.games.nuclea.NucleaActivity
import com.Atom2Universe.app.games.reflex.ReflexActivity
import com.Atom2Universe.app.games.solitaire.SolitaireActivity
import com.Atom2Universe.app.games.sudoku.SudokuActivity
import com.Atom2Universe.app.games.minesweeper.MinesweeperActivity
import com.Atom2Universe.app.hub.HubTile

/** Catalogue partagé par le hub et les statistiques. */
object GamesCatalog {
    /**
     * Les jeux qui ne tournent pas sans leurs images protégées (chiffrées sur GitHub par git-crypt, voir
     * `.gitattributes`) : un fichier témoin par jeu. Dans une copie du dépôt sans la clé, ces jeux disparaissent
     * de l'appli au lieu de planter.
     */
    private val protectedGames = mapOf(
        "survivor" to "pixel/polices/commune.txt",
        "roguelike" to "pixel/polices/commune.txt",
        "starswar" to "pixel/polices/commune.txt",
        "particules" to "pixel/polices/commune.txt",
        "jackpot" to "pixel/polices/commune.txt",
        "flipper" to "pixel/polices/commune.txt",
        "glutton" to "glutton/city_0.webp",
        "papattes" to "papattes/sprites.json",
        "mochi" to "mochi/bee.webp",
        "mercerie" to "mercerie/piece_1.webp",
        "mahjong" to "mahjong/porcelain_atlas.webp",
        "golf" to "golf/textures/green.webp",
    )

    val tiles: List<HubTile> by lazy {
        val assets = com.Atom2Universe.app.A2UApplication.appContext.assets
        val missing = protectedGames.values.toSet().filterNot { com.Atom2Universe.app.util.SecureAssets.readable(assets, it) }
        allTiles.filter { protectedGames[it.id] !in missing }
    }

    private val allTiles: List<HubTile> = listOf(
        HubTile(
            id = "clicker",
            titleRes = R.string.hub_clicker_title,
            descriptionRes = R.string.hub_clicker_desc,
            iconRes = R.drawable.ic_clicker,
            defaultColorRes = R.color.audio_hub_tile_clicker,
            activityClass = MainClickerActivity::class.java
        ),
        HubTile(
            id = "billiards",
            titleRes = R.string.billiard_title,
            descriptionRes = R.string.billiard_description,
            iconRes = android.R.drawable.ic_menu_compass,
            defaultColorRes = R.color.game_tile_balance,
            activityClass = com.Atom2Universe.app.games.billiards.BilliardActivity::class.java
        ),
        HubTile(
            id = "golf",
            titleRes = R.string.golf_title,
            descriptionRes = R.string.golf_description,
            iconRes = R.drawable.ic_golf,
            defaultColorRes = R.color.game_tile_golf,
            activityClass = com.Atom2Universe.app.games.golf.classic.ClassicGolfActivity::class.java
        ),
        HubTile(
            id = "survivor",
            titleRes = R.string.survivor_title,
            descriptionRes = R.string.survivor_description,
            iconRes = android.R.drawable.ic_menu_compass,
            defaultColorRes = R.color.game_tile_survivor,
            activityClass = SurvivorActivity::class.java
        ),
        HubTile(
            id = "roguelike",
            titleRes = R.string.roguelike_title,
            descriptionRes = R.string.roguelike_description,
            iconRes = android.R.drawable.ic_menu_mapmode,
            defaultColorRes = R.color.game_tile_roguelike,
            activityClass = RoguelikeActivity::class.java
        ),
        HubTile(
            id = "starswar",
            titleRes = R.string.space_fight_title,
            descriptionRes = R.string.space_fight_description,
            iconRes = R.drawable.ic_space_fight,
            defaultColorRes = R.color.game_tile_starswar,
            activityClass = SpaceFightActivity::class.java
        ),
        HubTile(
            id = "particules",
            titleRes = R.string.particules_title,
            descriptionRes = R.string.particules_description,
            iconRes = android.R.drawable.ic_menu_rotate,
            defaultColorRes = R.color.game_tile_particules,
            activityClass = ParticulesActivity::class.java
        ),
        HubTile(
            id = "jackpot",
            titleRes = R.string.jackpot_title,
            descriptionRes = R.string.jackpot_description,
            iconRes = android.R.drawable.star_big_on,
            defaultColorRes = R.color.game_tile_jackpot,
            activityClass = com.Atom2Universe.app.games.jackpot.JackpotActivity::class.java
        ),
        HubTile(
            id = "flipper",
            titleRes = R.string.flipper_title,
            descriptionRes = R.string.flipper_description,
            iconRes = android.R.drawable.star_big_on,
            defaultColorRes = R.color.game_tile_flipper,
            activityClass = com.Atom2Universe.app.games.flipper.FlipperActivity::class.java
        ),
        HubTile(
            id = "motocross",
            titleRes = R.string.motocross_title,
            descriptionRes = R.string.motocross_description,
            iconRes = android.R.drawable.ic_menu_directions,
            defaultColorRes = R.color.game_tile_motocross,
            activityClass = MotocrossActivity::class.java
        ),
        HubTile(
            id = "cosmorun",
            titleRes = R.string.cosmo_run_hub_title,
            descriptionRes = R.string.cosmo_run_hub_desc,
            iconRes = android.R.drawable.ic_menu_directions,
            defaultColorRes = R.color.game_tile_cosmorun,
            activityClass = CosmoRunActivity::class.java
        ),
        HubTile(
            id = "papattes",
            titleRes = R.string.papattes_title,
            descriptionRes = R.string.papattes_description,
            iconRes = android.R.drawable.btn_star_big_on,
            defaultColorRes = R.color.game_tile_orbite,
            activityClass = com.Atom2Universe.app.games.papattes.PapattesActivity::class.java
        ),
        HubTile(
            id = "mochi",
            titleRes = R.string.mochi_title,
            descriptionRes = R.string.mochi_description,
            iconRes = android.R.drawable.btn_star_big_on,
            defaultColorRes = R.color.game_tile_orbite,
            activityClass = com.Atom2Universe.app.games.mochi.MochiActivity::class.java
        ),
        HubTile(
            id = "glutton",
            titleRes = R.string.glutton_title,
            descriptionRes = R.string.glutton_description,
            iconRes = android.R.drawable.btn_star_big_on,
            defaultColorRes = R.color.game_tile_orbite,
            activityClass = com.Atom2Universe.app.games.glutton.GluttonActivity::class.java
        ),
        HubTile(
            id = "nuclea",
            titleRes = R.string.nuclea_title,
            descriptionRes = R.string.nuclea_description,
            iconRes = android.R.drawable.ic_menu_rotate,
            defaultColorRes = R.color.game_tile_nuclea,
            activityClass = NucleaActivity::class.java
        ),
        HubTile(
            id = "orbite",
            titleRes = R.string.orbite_title,
            descriptionRes = R.string.orbite_description,
            iconRes = android.R.drawable.ic_menu_rotate,
            defaultColorRes = R.color.game_tile_orbite,
            activityClass = OrbiteActivity::class.java
        ),
        HubTile(
            id = "reflex",
            titleRes = R.string.reflex_title,
            descriptionRes = R.string.reflex_description,
            iconRes = android.R.drawable.ic_menu_view,
            defaultColorRes = R.color.game_tile_reflex,
            activityClass = ReflexActivity::class.java
        ),
        HubTile(
            id = "trebuchet",
            titleRes = R.string.trebuchet_title,
            descriptionRes = R.string.trebuchet_description,
            iconRes = android.R.drawable.ic_menu_send,
            defaultColorRes = R.color.game_tile_trebuchet,
            activityClass = TrebuchetActivity::class.java
        ),
        HubTile(
            id = "toybox_racers",
            titleRes = R.string.toybox_racers_title,
            descriptionRes = R.string.toybox_racers_description,
            iconRes = R.drawable.ic_toybox_racers,
            defaultColorRes = R.color.game_tile_toybox_racers,
            activityClass = ToyboxRacersActivity::class.java
        ),
        HubTile(
            id = "infernale",
            titleRes = R.string.infernale_title,
            descriptionRes = R.string.infernale_description,
            iconRes = android.R.drawable.ic_menu_manage,
            defaultColorRes = R.color.game_tile_caves,
            activityClass = com.Atom2Universe.app.games.infernale.InfernaleMenuActivity::class.java
        ),
        HubTile(
            id = "balance",
            titleRes = R.string.balance_title,
            descriptionRes = R.string.balance_description,
            iconRes = android.R.drawable.ic_menu_sort_by_size,
            defaultColorRes = R.color.game_tile_balance,
            activityClass = BalanceMenuActivity::class.java
        ),
        HubTile(
            id = "bigger",
            titleRes = R.string.bigger_title,
            descriptionRes = R.string.bigger_description,
            iconRes = android.R.drawable.ic_menu_upload,
            defaultColorRes = R.color.game_tile_bigger,
            activityClass = BiggerActivity::class.java
        ),
        HubTile(
            id = "ricochet",
            titleRes = R.string.enamel_title,
            descriptionRes = R.string.ricochet_menu_description,
            iconRes = android.R.drawable.ic_menu_compass,
            defaultColorRes = R.color.game_tile_bigger,
            activityClass = RicochetMenuActivity::class.java
        ),
        HubTile(
            id = "colorstack",
            titleRes = R.string.color_stack_title,
            descriptionRes = R.string.color_stack_description,
            iconRes = android.R.drawable.ic_menu_slideshow,
            defaultColorRes = R.color.game_tile_colorstack,
            activityClass = ColorStackMenuActivity::class.java
        ),
        HubTile(
            id = "mercerie",
            titleRes = R.string.mercerie_title,
            descriptionRes = R.string.mercerie_description,
            iconRes = android.R.drawable.btn_star_big_on,
            defaultColorRes = R.color.game_tile_match3,
            activityClass = com.Atom2Universe.app.games.mercerie.MercerieActivity::class.java
        ),
        HubTile(
            id = "mahjong",
            titleRes = R.string.mj_title,
            descriptionRes = R.string.mj_description,
            iconRes = android.R.drawable.ic_menu_gallery,
            defaultColorRes = R.color.game_tile_solitaire,
            activityClass = com.Atom2Universe.app.games.mahjong.MahjongActivity::class.java
        ),
        HubTile(
            id = "atomblocks",
            titleRes = R.string.ab_title,
            descriptionRes = R.string.ab_description,
            iconRes = android.R.drawable.ic_menu_slideshow,
            defaultColorRes = R.color.game_tile_match3,
            activityClass = com.Atom2Universe.app.games.atomblocks.AtomBlocksActivity::class.java
        ),
        HubTile(
            id = "bulles",
            titleRes = R.string.bulles_title,
            descriptionRes = R.string.bulles_description,
            iconRes = android.R.drawable.btn_star_big_on,
            defaultColorRes = R.color.game_tile_bulles,
            activityClass = com.Atom2Universe.app.games.bulles.BullesActivity::class.java
        ),
        HubTile(
            id = "memory",
            titleRes = R.string.memory_title,
            descriptionRes = R.string.memory_description,
            iconRes = android.R.drawable.ic_menu_gallery,
            defaultColorRes = R.color.game_tile_memory,
            activityClass = MemoryActivity::class.java
        ),
        HubTile(
            id = "jigsaw",
            titleRes = R.string.jigsaw_title,
            descriptionRes = R.string.jigsaw_description,
            iconRes = android.R.drawable.ic_menu_gallery,
            defaultColorRes = R.color.game_tile_memory,
            activityClass = com.Atom2Universe.app.games.jigsaw.JigsawActivity::class.java
        ),
        HubTile(
            id = "sudoku",
            titleRes = R.string.sudoku_title,
            descriptionRes = R.string.sudoku_description,
            iconRes = android.R.drawable.ic_dialog_dialer,
            defaultColorRes = R.color.game_tile_sudoku,
            activityClass = SudokuActivity::class.java
        ),
        HubTile(
            id = "link",
            titleRes = R.string.link_title,
            descriptionRes = R.string.link_description,
            iconRes = android.R.drawable.ic_menu_share,
            defaultColorRes = R.color.game_tile_link,
            activityClass = LinkActivity::class.java
        ),
        HubTile(
            id = "caves",
            titleRes = R.string.cave_title,
            descriptionRes = R.string.cave_description,
            iconRes = android.R.drawable.ic_menu_mapmode,
            defaultColorRes = R.color.game_tile_caves,
            activityClass = CaveWorldMenuActivity::class.java
        ),
        HubTile(
            id = "farm",
            titleRes = R.string.farm_title,
            descriptionRes = R.string.farm_description,
            iconRes = android.R.drawable.ic_menu_gallery,
            defaultColorRes = R.color.game_tile_caves,
            activityClass = com.Atom2Universe.app.games.farm.FarmActivity::class.java
        ),
        HubTile(
            id = "hexrunner",
            titleRes = R.string.hex_runner_hub_title,
            descriptionRes = R.string.hex_runner_hub_desc,
            iconRes = android.R.drawable.ic_menu_rotate,
            defaultColorRes = R.color.game_tile_hexrunner,
            activityClass = HexRunnerActivity::class.java
        ),
        HubTile(
            id = "wavesurf",
            titleRes = R.string.wave_surf_title,
            descriptionRes = R.string.wave_surf_description,
            iconRes = android.R.drawable.ic_menu_compass,
            defaultColorRes = R.color.game_tile_wavesurf,
            activityClass = WaveSurfActivity::class.java
        ),
        HubTile(
            id = "flappycat",
            titleRes = R.string.flappy_cat_title,
            descriptionRes = R.string.flappy_cat_description,
            iconRes = android.R.drawable.ic_menu_compass,
            defaultColorRes = R.color.game_tile_flappycat,
            activityClass = FlappyCatActivity::class.java
        ),
        HubTile(
            id = "hotpotato",
            titleRes = R.string.hot_potato_title,
            descriptionRes = R.string.hot_potato_description,
            iconRes = android.R.drawable.ic_menu_compass,
            defaultColorRes = R.color.game_tile_hotpotato,
            activityClass = HotPotatoActivity::class.java
        ),
        HubTile(
            id = "chess",
            titleRes = R.string.chess_title,
            descriptionRes = R.string.chess_description,
            iconRes = android.R.drawable.ic_menu_sort_by_size,
            defaultColorRes = R.color.game_tile_chess,
            activityClass = ChessActivity::class.java
        ),
        HubTile(
            id = "draughts",
            titleRes = R.string.draughts_title,
            descriptionRes = R.string.draughts_description,
            iconRes = android.R.drawable.ic_menu_sort_by_size,
            defaultColorRes = R.color.game_tile_draughts,
            activityClass = DraughtsActivity::class.java
        ),
        HubTile(
            id = "othello",
            titleRes = R.string.othello_title,
            descriptionRes = R.string.othello_hub_desc,
            iconRes = android.R.drawable.ic_menu_sort_by_size,
            defaultColorRes = R.color.game_tile_othello,
            activityClass = OthelloActivity::class.java
        ),
        HubTile(
            id = "solitaire",
            titleRes = R.string.solitaire_title,
            descriptionRes = R.string.solitaire_description,
            iconRes = android.R.drawable.ic_menu_gallery,
            defaultColorRes = R.color.game_tile_solitaire,
            activityClass = SolitaireActivity::class.java
        ),
        HubTile(
            id = "blackjack",
            titleRes = R.string.blackjack_title,
            descriptionRes = R.string.blackjack_description,
            iconRes = android.R.drawable.ic_menu_gallery,
            defaultColorRes = R.color.game_tile_blackjack,
            activityClass = BlackjackActivity::class.java
        ),
        HubTile(
            id = "roulette",
            titleRes = R.string.roulette_title,
            descriptionRes = R.string.roulette_description,
            iconRes = android.R.drawable.ic_menu_rotate,
            defaultColorRes = R.color.game_tile_roulette,
            activityClass = RouletteActivity::class.java
        ),
        HubTile(
            id = "game2048",
            titleRes = R.string.game2048_title,
            descriptionRes = R.string.game2048_description,
            iconRes = android.R.drawable.ic_menu_sort_by_size,
            defaultColorRes = R.color.game_tile_game2048,
            activityClass = Game2048Activity::class.java
        ),
        HubTile(
            id = "minesweeper",
            titleRes = R.string.minesweeper_title,
            descriptionRes = R.string.minesweeper_description,
            iconRes = android.R.drawable.ic_menu_info_details,
            defaultColorRes = R.color.game_tile_minesweeper,
            activityClass = MinesweeperActivity::class.java
        ),
        HubTile(
            id = "sokoban",
            titleRes = R.string.sokoban_title,
            descriptionRes = R.string.sokoban_description,
            iconRes = android.R.drawable.ic_menu_sort_by_size,
            defaultColorRes = R.color.game_tile_sokoban,
            activityClass = SokobanActivity::class.java
        ),
        HubTile(
            id = "match3",
            titleRes = R.string.match3_title,
            descriptionRes = R.string.match3_description,
            iconRes = android.R.drawable.ic_menu_slideshow,
            defaultColorRes = R.color.game_tile_match3,
            activityClass = Match3Activity::class.java
        ),
        HubTile(
            id = "circles",
            titleRes = R.string.circles_hub_title,
            descriptionRes = R.string.circles_hub_desc,
            iconRes = android.R.drawable.ic_menu_rotate,
            defaultColorRes = R.color.game_tile_circles,
            activityClass = CirclesActivity::class.java
        ),
        HubTile(
            id = "pipetap",
            titleRes = R.string.pipetap_title,
            descriptionRes = R.string.pipetap_description,
            iconRes = android.R.drawable.ic_menu_rotate,
            defaultColorRes = R.color.game_tile_pipetap,
            activityClass = PipeTapActivity::class.java
        ),
        HubTile(
            id = "theline",
            titleRes = R.string.the_line_title,
            descriptionRes = R.string.the_line_description,
            iconRes = android.R.drawable.ic_menu_edit,
            defaultColorRes = R.color.the_line_active,
            activityClass = TheLineActivity::class.java
        ),
        HubTile(
            id = "starbridges",
            titleRes = R.string.starbridges_title,
            descriptionRes = R.string.starbridges_description,
            iconRes = android.R.drawable.ic_menu_compass,
            defaultColorRes = R.color.game_tile_starbridges,
            activityClass = StarBridgesActivity::class.java
        ),
        HubTile(
            id = "escape_labyrinth",
            titleRes = R.string.escape_title,
            descriptionRes = R.string.escape_description,
            iconRes = android.R.drawable.ic_menu_compass,
            defaultColorRes = R.color.game_tile_escape_labyrinth,
            activityClass = EscapeLabyrinthActivity::class.java
        ),
        // Pousse-pièces : dernier des grands jeux.
        HubTile(
            id = "coinpusher",
            titleRes = R.string.coinpusher_title,
            descriptionRes = R.string.coinpusher_description,
            iconRes = android.R.drawable.ic_menu_compass,
            defaultColorRes = R.color.game_tile_balance,
            activityClass = com.Atom2Universe.app.games.coinpusher.CoinPusherMenuActivity::class.java
        )
    ) + com.Atom2Universe.app.games.kit.KitGames.tiles +
        com.Atom2Universe.app.games.cards.CardGames.tiles


    /**
     * Les tuiles de la seconde file du hub (action, simulation, jeux « gros ») ; toutes les autres
     * commencent dans la file des casse-têtes. Le joueur peut ensuite les passer d'une file à l'autre.
     */
    val bigGameIds: Set<String> = setOf(
        "clicker", "billiards", "coinpusher", "golf", "trebuchet", "infernale", "toybox_racers",
        "caves", "farm", "roguelike", "survivor", "starswar", "nuclea", "orbite", "reflex", "particules", "jackpot", "flipper",
        "motocross", "cosmorun", "hexrunner", "wavesurf", "flappycat", "hotpotato", "mochi", "glutton", "papattes",
        "roulette", "escape_labyrinth"
    )

    fun orderedTiles(context: Context): List<HubTile> {
        val prefs = context.getSharedPreferences("games_hub_prefs", Context.MODE_PRIVATE)
        GamesHubMigration.separateRicochet(prefs)
        GamesHubMigration.raiseFrontRow(prefs)
        GamesHubMigration.coinPusherLast(prefs)
        fun order(key: String) = prefs.getString(key, "").orEmpty().split(",").filter { it.isNotBlank() }
        // Les deux files l'une après l'autre : casse-têtes, puis grands jeux.
        val ids = (order("tile_order") + order("tile_order_1")).distinct()
        val ordered = ids.mapNotNull { id -> tiles.find { it.id == id } } + tiles.filter { it.id !in ids }
        // Tant que le hub n'a pas rangé ses deux files, l'ordre enregistré est ignoré.
        return if (prefs.getBoolean("panes_v2", false)) ordered else tiles
    }
}
