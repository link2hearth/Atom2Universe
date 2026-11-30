package com.Atom2Universe.app.midi.ui

import android.content.Context
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.PopupMenu
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.Atom2Universe.app.R
import com.Atom2Universe.app.midi.data.MidiTrack
import com.google.android.material.button.MaterialButton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File

/**
 * L'onglet Classiques : des pièces de piano du domaine public (CC0) livrées avec l'appli, en deux niveaux — la liste
 * des compositeurs, puis les pièces du compositeur ouvert — avec un filtre de niveau. Les fichiers sont dans
 * `assets/midi/classiques/` avec leur `catalogue.json` ; ils sont recopiés dans les fichiers de l'appli au premier
 * usage, pour que le lecteur et la pratique les lisent comme les fichiers du joueur.
 */
class ClassicsFragment : Fragment() {

    private class Piece(val composer: String, val title: String, val level: Int, val seconds: Int, val path: String)

    private var pieces: List<Piece> = emptyList()
    private var level = 0 // 0 = tous
    /** Compositeur ouvert, ou null pour la liste des compositeurs. */
    private var openComposer: String? = null
    private lateinit var levelButton: MaterialButton
    private val adapter = Adapter()

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View =
        inflater.inflate(R.layout.fragment_midi_classics, container, false)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        levelButton = view.findViewById(R.id.classics_level)
        levelButton.setOnClickListener { showLevelMenu() }
        view.findViewById<RecyclerView>(R.id.classics_list).apply {
            layoutManager = LinearLayoutManager(context)
            adapter = this@ClassicsFragment.adapter
        }
        updateLevelButton()
        val context = requireContext().applicationContext
        // La langue choisie dans l'appli (LocaleHelper), pas forcément celle du téléphone.
        val french = resources.configuration.locales[0].language == "fr"
        viewLifecycleOwner.lifecycleScope.launch {
            pieces = withContext(Dispatchers.IO) { load(context, french) }
            refresh()
        }
    }

    /** Le bouton retour du module : ferme le compositeur ouvert, ou laisse quitter le module. */
    fun onBackPressed(): Boolean {
        if (openComposer == null) return false
        openComposer = null
        refresh()
        return true
    }

    private fun load(context: Context, french: Boolean): List<Piece> {
        val json = context.assets.open("$ROOT/catalogue.json").bufferedReader().use { it.readText() }
        val list = JSONObject(json).getJSONArray("pieces")
        return (0 until list.length()).map { i ->
            val o = list.getJSONObject(i)
            Piece(o.getString("composer"), o.getString(if (french) "fr" else "en"), o.getInt("level"),
                o.getInt("seconds"), o.getString("path"))
        }
    }

    private fun levelName(l: Int) = getString(when (l) {
        1 -> R.string.midi_classics_level_1
        2 -> R.string.midi_classics_level_2
        3 -> R.string.midi_classics_level_3
        else -> R.string.midi_classics_level_all
    })

    private fun updateLevelButton() { levelButton.text = levelName(level) }

    private fun showLevelMenu() {
        val menu = PopupMenu(requireContext(), levelButton)
        for (l in 0..3) menu.menu.add(0, l, l, levelName(l))
        menu.setOnMenuItemClickListener { item -> level = item.itemId; updateLevelButton(); refresh(); true }
        menu.show()
    }

    private fun shown() = pieces.filter { level == 0 || it.level == level }

    /** Les compositeurs (racine) ou les pièces du compositeur ouvert, selon le niveau choisi. */
    private fun refresh() {
        val composer = openComposer
        adapter.pieceMode = composer != null
        adapter.rows = if (composer == null) {
            shown().groupBy { it.composer }.map { (name, list) -> Composer(name, list.size) }
                .sortedBy { it.name.substringAfterLast(' ') }
        } else {
            shown().filter { it.composer == composer }
        }
        adapter.notifyDataSetChanged()
    }

    private class Composer(val name: String, val count: Int)

    /** Joue la pièce touchée, puis les autres pièces montrées du même compositeur. */
    private fun play(piece: Piece) {
        val group = shown().filter { it.composer == piece.composer }
        val context = requireContext().applicationContext
        val album = getString(R.string.midi_nav_classics)
        viewLifecycleOwner.lifecycleScope.launch {
            val tracks = withContext(Dispatchers.IO) {
                group.map { p ->
                    val file = copyOut(context, p.path)
                    // Un numéro négatif propre à chaque pièce : jamais celui d'un fichier de la bibliothèque du joueur.
                    MidiTrack(id = -1000L - pieces.indexOf(p), title = p.title, artist = p.composer, album = album,
                        filePath = file.absolutePath, duration = p.seconds * 1000L, dateAdded = 0L, fileSize = file.length())
                }
            }
            (activity as? MidiPlayerActivity)?.playTracks(tracks, group.indexOf(piece))
        }
    }

    private fun copyOut(context: Context, path: String): File {
        val file = File(context.filesDir, "$ROOT/$path")
        if (!file.exists()) {
            file.parentFile?.mkdirs()
            context.assets.open("$ROOT/$path").use { input -> file.outputStream().use { input.copyTo(it) } }
        }
        return file
    }

    private inner class Adapter : RecyclerView.Adapter<RecyclerView.ViewHolder>() {
        var rows: List<Any> = emptyList()
        var pieceMode = false

        override fun getItemCount() = rows.size

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
            val layout = if (viewType == 1) R.layout.item_classic_piece else R.layout.item_classic_composer
            return object : RecyclerView.ViewHolder(
                LayoutInflater.from(parent.context).inflate(layout, parent, false)) {}
        }

        override fun getItemViewType(position: Int) = if (rows[position] is Piece) 1 else 0

        override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
            when (val row = rows[position]) {
                is Piece -> {
                    holder.itemView.findViewById<TextView>(R.id.piece_title).text = row.title
                    holder.itemView.findViewById<TextView>(R.id.piece_info).text = getString(
                        R.string.midi_classics_piece_info, levelName(row.level), row.seconds / 60, row.seconds % 60)
                    holder.itemView.setOnClickListener { play(row) }
                }
                is Composer -> {
                    holder.itemView.findViewById<TextView>(R.id.composer_name).text = row.name
                    holder.itemView.findViewById<TextView>(R.id.composer_count).text =
                        resources.getQuantityString(R.plurals.midi_classics_count, row.count, row.count)
                    holder.itemView.setOnClickListener { openComposer = row.name; refresh() }
                }
            }
        }
    }

    companion object {
        private const val ROOT = "midi/classiques"
    }
}
