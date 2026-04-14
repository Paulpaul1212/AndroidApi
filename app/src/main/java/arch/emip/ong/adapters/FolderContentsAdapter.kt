package arch.emip.ong.adapters

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import arch.emip.ong.R
import arch.emip.ong.models.Folder
import arch.emip.ong.models.ScannedFile

/**
 * Combined RecyclerView Adapter that shows FOLDERS first, then FILES.
 * Supports two view types with different layouts.
 *
 * Folders → click to navigate inside, long-press for options
 * Files   → click to open PDF, long-press for options
 */
class FolderContentsAdapter(
    private var folders: List<Folder>,
    private var files: List<ScannedFile>,
    private val subfolderCounts: Map<String, Int>,
    private val fileCounts: Map<String, Int>,
    private val onFolderClick: (Folder) -> Unit,
    private val onFolderLongClick: (Folder) -> Unit,
    private val onFileClick: (ScannedFile) -> Unit,
    private val onFileLongClick: (ScannedFile) -> Unit
) : RecyclerView.Adapter<RecyclerView.ViewHolder>() {

    companion object {
        private const val TYPE_FOLDER = 0
        private const val TYPE_FILE = 1
    }

    // ─── View Holders ──────────────────────────────────────────

    class FolderViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val icon: ImageView = view.findViewById(R.id.folderIcon)
        val name: TextView = view.findViewById(R.id.folderName)
        val details: TextView = view.findViewById(R.id.folderDetails)
        val arrow: ImageView = view.findViewById(R.id.folderArrow)
    }

    class FileViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val icon: ImageView = view.findViewById(R.id.fileIcon)
        val name: TextView = view.findViewById(R.id.fileName)
        val details: TextView = view.findViewById(R.id.fileDetails)
        val pageCount: TextView = view.findViewById(R.id.filePageCount)
    }

    // ─── Adapter Methods ───────────────────────────────────────

    override fun getItemViewType(position: Int): Int {
        return if (position < folders.size) TYPE_FOLDER else TYPE_FILE
    }

    override fun getItemCount() = folders.size + files.size

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        val inflater = LayoutInflater.from(parent.context)
        return when (viewType) {
            TYPE_FOLDER -> FolderViewHolder(
                inflater.inflate(R.layout.item_folder, parent, false)
            )
            else -> FileViewHolder(
                inflater.inflate(R.layout.item_scanned_file, parent, false)
            )
        }
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        when (holder) {
            is FolderViewHolder -> {
                val folder = folders[position]
                holder.name.text = folder.name

                val subCount = subfolderCounts[folder.id] ?: 0
                val fileCount = fileCounts[folder.id] ?: 0
                val parts = mutableListOf<String>()
                if (subCount > 0) parts.add("$subCount ${if (subCount == 1) "folder" else "foldere"}")
                if (fileCount > 0) parts.add("$fileCount ${if (fileCount == 1) "fișier" else "fișiere"}")
                holder.details.text = if (parts.isEmpty()) "Gol" else parts.joinToString(" · ")

                holder.itemView.setOnClickListener { onFolderClick(folder) }
                holder.itemView.setOnLongClickListener {
                    onFolderLongClick(folder)
                    true
                }
            }
            is FileViewHolder -> {
                val file = files[position - folders.size]
                holder.name.text = file.name
                holder.details.text = "${file.formattedDate()} · ${file.formattedSize()}"
                holder.pageCount.text = "${file.pageCount} ${if (file.pageCount == 1) "pag" else "pag"}"

                holder.itemView.setOnClickListener { onFileClick(file) }
                holder.itemView.setOnLongClickListener {
                    onFileLongClick(file)
                    true
                }
            }
        }
    }

    // ─── Update Data ───────────────────────────────────────────

    fun updateData(
        newFolders: List<Folder>,
        newFiles: List<ScannedFile>,
        newSubfolderCounts: Map<String, Int>,
        newFileCounts: Map<String, Int>
    ) {
        folders = newFolders
        files = newFiles
        // Note: counts are passed via constructor; for simplicity we recreate adapter
        notifyDataSetChanged()
    }
}
