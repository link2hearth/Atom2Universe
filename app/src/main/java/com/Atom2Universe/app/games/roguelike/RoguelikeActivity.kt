package com.Atom2Universe.app.games.roguelike

import android.app.AlertDialog
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.View
import android.widget.*
import androidx.lifecycle.lifecycleScope
import com.Atom2Universe.app.R
import com.Atom2Universe.app.ThemedActivity
import com.Atom2Universe.app.games.pixel.PxAudio
import com.Atom2Universe.app.games.roguelike.demo.DungeonArtDemoActivity
import com.Atom2Universe.app.util.enableImmersiveMode
import androidx.core.content.edit

open class RoguelikeActivity : ThemedActivity() {
    protected open val testMode = false
    private var testButton: Button? = null

    private lateinit var gameView:     RoguelikeView
    private lateinit var combatView:   CombatView
    private lateinit var inventory:    InventoryPanel
    private lateinit var lexicon:      LexiconPanel
    private lateinit var forge:        ForgePanel

    private lateinit var game: RoguelikeGame
    private val saveHandler = Handler(Looper.getMainLooper())
    private val deferredSave = Runnable { SaveManager.saveState(this, game) }
    /** Une sauvegarde complète est déjà demandée pour la fin de ce geste. */
    private var savePosted = false
    private val postedSave = Runnable { writeSave() }

    private val sfx   by lazy { RoguelikeSoundEngine(lifecycleScope) }
    private val music by lazy { DungeonProceduralMusic(lifecycleScope) }
    private val audioPrefs by lazy { getSharedPreferences("roguelike_settings", MODE_PRIVATE) }
    private var musicEnabled = true
    /** Vrai : la musique classique (les sons du Studio, [DgChip]) ; faux : la musique originale du donjon. */
    private var musicClassic = true
    private val classicAudio = PxAudio(DgChip(), "Donjon")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_roguelike)
        enableImmersiveMode()

        gameView     = findViewById(R.id.roguelike_view)
        combatView   = findViewById(R.id.roguelike_combat_view)
        musicEnabled = audioPrefs.getBoolean("music_enabled", true)
        musicClassic = audioPrefs.getBoolean("music_classic", true)
        gameView.musicOn = musicEnabled
        gameView.musicChoice = musicChoice()
        // Le bouton de la musique déroule trois choix : classique, originale, sans musique.
        gameView.onPickMusic = { choice ->
            musicEnabled = choice != 2
            if (choice != 2) musicClassic = choice == 0
            audioPrefs.edit { putBoolean("music_enabled", musicEnabled); putBoolean("music_classic", musicClassic) }
            applyMusic()
            gameView.musicOn = musicEnabled
            gameView.musicChoice = musicChoice()
            gameView.invalidate()
        }

        lexicon      = LexiconPanel(findViewById(R.id.roguelike_lexicon)) { game }
        inventory    = InventoryPanel(findViewById(R.id.roguelike_inventory), lexicon,
            onChanged = { saveNow(); refresh() },
            onClosed = { saveNow() })
        forge        = ForgePanel(findViewById(R.id.roguelike_forge), lexicon,
            onChanged = { saveNow(); refresh() },
            onLeave = { game.closeForge(); saveNow(); refresh() })
        // Sous un panneau opaque, la carte ne se redessine plus
        gameView.isCovered = { inventory.isOpen || lexicon.isOpen || forge.isOpen }

        gameView.onBack = { goBack() }
        // Accès testeur caché : Retour tenu trois secondes ouvre le mode d'essai.
        // Le joueur lambda n'a aucune raison de maintenir ce bouton.
        if (!testMode) gameView.onSecret = { startActivity(Intent(this, DungeonArtDemoActivity::class.java)) }
        gameView.onOpenInventory = {
            if (game.isExploring && !lexicon.isOpen) {
                if (inventory.isOpen) {
                    inventory.back()
                } else {
                    saveNow()
                    inventory.show(game)
                }
            }
        }
        // Retour : ferme d'abord le lexique, puis l'inventaire, s'ils sont ouverts
        onBackPressedDispatcher.addCallback(this, object : androidx.activity.OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = goBack()
        })

        // sfx et music démarrés dans onResume ; le moteur de sons refuse lui-même un double init EAS
        if (testMode) {
            attachGame(RoguelikeGame().also { DungeonTestPanel.unlock(it.hero) })
            testButton = Button(this).apply {
                setText(R.string.dungeon_test_tools)
                setOnClickListener {
                    if (game.isExploring && !inventory.isOpen && !lexicon.isOpen) {
                        DungeonTestPanel(this@RoguelikeActivity, { game }, { attachGame(it) }, { refresh() }).show()
                    }
                }
            }
            (combatView.parent.parent as LinearLayout).addView(testButton, 1)
            DungeonTestPanel(this, { game }, { attachGame(it) }, { refresh() }).show()
        } else {
            // Toujours la même partie : on reprend la sauvegarde, sans demander
            attachGame(SaveManager.load(this) ?: RoguelikeGame())
        }
    }

    // ── Cycle de vie — sauvegarde auto ───────────────────────────────────────────

    private fun musicChoice() = if (!musicEnabled) 2 else if (musicClassic) 0 else 1

    /** La musique originale ne tourne que si on l'a choisie ; la classique suit la scène dans [syncMusic]. */
    private fun applyMusic() {
        syncMusic()
        if (musicEnabled && !musicClassic) music.start() else music.stop()
    }

    override fun onPause() {
        super.onPause()
        music.stop()
        classicAudio.stop()
        sfx.stop()
        // La mort ne remet pas à zéro : on sauvegarde toujours (équipement, or, étage)
        writeSave()
    }

    override fun onResume() {
        super.onResume()
        enableImmersiveMode()
        sfx.start()
        classicAudio.start()
        applyMusic()
    }

    override fun onDestroy() {
        super.onDestroy()
        saveHandler.removeCallbacks(deferredSave)
        saveHandler.removeCallbacks(postedSave)
        music.stop()
        classicAudio.stop()
        sfx.stop()
    }

    // ── Attache un game ──────────────────────────────────────────────────────────

    /** Étage le plus profond jamais atteint, pour les stats jeux. */
    private fun saveBestFloorIfBetter(floor: Int) {
        if (testMode) return
        val prefs = getSharedPreferences("roguelike_save", MODE_PRIVATE)
        if (floor > prefs.getInt("best_floor", 0)) {
            prefs.edit { putInt("best_floor", floor) }
        }
    }

    private fun attachGame(g: RoguelikeGame) {
        game          = g
        gameView.game = g

        g.onFloorChanged = { floor -> saveBestFloorIfBetter(floor); saveNow() }
        g.onCombatStart  = { saveNow(); showCombat() }

        gameView.onMove          = { dx, dy ->
            val gold = g.hero.gold; val relics = g.hero.relics.size; val hp = g.hero.hp
            g.tryMove(dx, dy)
            // Or ou relique ramassés, repos au feu : le héros change, la sauvegarde de marche ne suffit pas
            if (g.hero.gold != gold || g.hero.relics.size != relics || g.hero.hp != hp) saveNow() else scheduleStateSave()
            refresh()
        }
        gameView.onCloseStairs   = { g.closeStairs(); scheduleStateSave(); refresh() }
        gameView.onDescend       = { sfx.onDescend(); g.descend(); saveNow(); refresh() }
        gameView.onEquipItem     = { g.equipPendingDrop(); saveNow(); refresh() }
        gameView.onStashDrop     = { g.stashPendingDrop(); saveNow(); refresh() }

        gameView.onRestartAfterDeath = {
            // La mort fait rejouer l'étage où l'on est tombé ; le feu de camp mène ensuite où l'on veut
            g.restartAfterDeath(atCheckpoint = false)
            saveNow()
            refresh()
        }
        // Le menu du feu de camp : tous les étages déjà découverts, ou refaire l'étage
        gameView.onTravel = { floor ->
            if (floor != g.floor) {
                g.travelFromCamp(floor)
                saveNow()
                refresh()
            }
        }
        gameView.onRegenerate = {
            g.regenerateCurrentFloor()
            saveNow()
            refresh()
        }

        combatView.onStrike    = { crit -> sfx.onPlayerAttack(crit) }
        combatView.onEnemyDied = { sfx.onMonsterDied() }
        combatView.onHeroHit   = { sfx.onPlayerHit() }
        combatView.onParry     = { perfect -> sfx.onParry(perfect) }
        combatView.onOutcomeShown = { syncMusic() }
        combatView.onFinished  = {
            g.finishCombat()
            saveNow()
            // Un poursuivant tout proche a pu relancer un combat pendant finishCombat
            if (g.combat == null) combatView.visibility = View.GONE
            refresh()
        }

        combatView.visibility = View.GONE
        inventory.hide()
        forge.hide()
        lexicon.hide()
        refresh()
    }

    private fun scheduleStateSave() {
        if (testMode) return
        saveHandler.removeCallbacks(deferredSave)
        saveHandler.postDelayed(deferredSave, 1_000L)
    }

    /** Plusieurs demandes dans le même geste (fin de combat puis combat enchaîné…) : une seule écriture. */
    private fun saveNow() {
        saveHandler.removeCallbacks(deferredSave)
        if (testMode || savePosted) return
        savePosted = true
        saveHandler.post(postedSave)
    }

    private fun writeSave() {
        saveHandler.removeCallbacks(deferredSave)
        saveHandler.removeCallbacks(postedSave)
        savePosted = false
        if (testMode) return
        // Quitter sur l'écran de victoire : l'or et le butin sont versés avant d'écrire
        game.settleVictory()
        SaveManager.save(this, game)
    }

    private fun goBack() {
        when {
            lexicon.isOpen   -> lexicon.back()
            inventory.isOpen -> inventory.back()
            forge.isOpen     -> forge.back()
            // Un combat et son écran de fin ne se quittent pas par Retour
            game.combat != null -> {}
            else             -> finish()
        }
    }

    private fun showCombat() {
        val c = game.combat ?: return
        combatView.visibility = View.VISIBLE
        combatView.start(c, game.heroSpritePath)
        syncMusic()
    }

    private fun syncMusic() {
        val c = game.combat
        // Musique coupée : le moteur de sons ne tourne que le temps d'un combat
        sfx.setNeeded((musicEnabled && !musicClassic) || c != null)
        val mode = when {
            c != null && combatView.isOutcomeShown && c.phase == CombatPhase.VICTORY -> DungeonProceduralMusic.Mode.VICTORY
            c != null && combatView.isOutcomeShown && c.phase == CombatPhase.DEFEAT -> DungeonProceduralMusic.Mode.DEFEAT
            c != null -> DungeonProceduralMusic.Mode.BATTLE
            game.deathReport != null -> DungeonProceduralMusic.Mode.SILENT
            else -> DungeonProceduralMusic.Mode.EXPLORE
        }
        val pos = game.playerPos
        val theme = game.level.themeAt(pos.x, pos.y)
        val backdrop = c?.backdrop ?: game.level.backdropAt(pos).takeIf { it == DungeonBackdrop.CRYPT }
        music.setScene(theme, backdrop, if (musicClassic) DungeonProceduralMusic.Mode.SILENT else mode)
        classicAudio.chip.music(if (musicEnabled && musicClassic) DgChip.track(DungeonSoundtrack.region(theme, backdrop), mode) else -1)
    }

    private fun refresh() {
        syncMusic()
        // La forge s'ouvre quand le héros marche dessus, et se ferme quand le jeu la referme
        if (game.forgeOpen && !forge.isOpen) forge.show(game)
        else if (!game.forgeOpen && forge.isOpen) forge.hide()
        testButton?.isEnabled = game.isExploring
        gameView.invalidate()
    }
}
