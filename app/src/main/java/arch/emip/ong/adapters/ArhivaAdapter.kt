package arch.emip.ong.adapters

import android.graphics.Color
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import arch.emip.ong.R
import arch.emip.ong.models.UserArchFisierDto
import arch.emip.ong.models.UserArchFolderDto

/**
 * Adapter pentru tab-ul Arhivă — afișează foldere API + fișiere API.
 * ViewType 0 → folder (item_arhiva_folder)
 * ViewType 1 → fișier (item_arhiva_file)
 */
class ArhivaAdapter(
    private var folders: List<UserArchFolderDto> = emptyList(),
    private var files: List<UserArchFisierDto>   = emptyList(),
    private val onFolderClick:     (UserArchFolderDto) -> Unit,
    private val onFolderLongClick: (UserArchFolderDto) -> Unit,
    private val onFileClick:       (UserArchFisierDto) -> Unit,
    private val onFileLongClick:   (UserArchFisierDto) -> Unit
) : RecyclerView.Adapter<RecyclerView.ViewHolder>() {

    companion object {
        private const val TYPE_FOLDER = 0
        private const val TYPE_FILE   = 1
    }

    // ── ViewHolders ───────────────────────────────────────────────

    private var knownContentIds: Set<Int> = emptySet()

    class FolderViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val icon: ImageView = view.findViewById(R.id.arhivaFolderIcon)
        val name: TextView  = view.findViewById(R.id.arhivaFolderName)
        val date: TextView  = view.findViewById(R.id.arhivaFolderDate)
    }

    class FileViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val ext:  TextView = view.findViewById(R.id.arhivaFileExt)
        val name: TextView = view.findViewById(R.id.arhivaFileName)
        val size: TextView = view.findViewById(R.id.arhivaFileSize)
        val date: TextView = view.findViewById(R.id.arhivaFileDate)
    }

    // ── Adapter ───────────────────────────────────────────────────

    override fun getItemViewType(position: Int) =
        if (position < folders.size) TYPE_FOLDER else TYPE_FILE

    override fun getItemCount() = folders.size + files.size

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        val inf = LayoutInflater.from(parent.context)
        return when (viewType) {
            TYPE_FOLDER -> FolderViewHolder(inf.inflate(R.layout.item_arhiva_folder, parent, false))
            else        -> FileViewHolder(inf.inflate(R.layout.item_arhiva_file, parent, false))
        }
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        when (holder) {
            is FolderViewHolder -> {
                val folder = folders[position]
                holder.icon.setImageResource(if (folder.folderID in knownContentIds) R.drawable.ic_folder_filled else R.drawable.ic_folder_empty)
                holder.name.text = folder.folderNume
                holder.date.text = formatDate(folder.createdDate)
                holder.itemView.setOnClickListener     { onFolderClick(folder) }
                holder.itemView.setOnLongClickListener { onFolderLongClick(folder); true }
            }
            is FileViewHolder -> {
                val file = files[position - folders.size]
                val ext  = file.fisierExtensie?.uppercase()?.take(4) ?: "FILE"
                holder.ext.text  = ext
                holder.name.text = file.fisierNume
                holder.size.text = file.formattedSize()
                holder.date.text = formatDate(file.createdDate)
                // Culoare badge extensie
                holder.ext.setBackgroundColor(extColor(file.fisierExtensie))
                holder.itemView.setOnClickListener     { onFileClick(file) }
                holder.itemView.setOnLongClickListener { onFileLongClick(file); true }
            }
        }
    }

    fun update(newFolders: List<UserArchFolderDto>, newFiles: List<UserArchFisierDto>) {
        folders = newFolders
        files   = newFiles
        notifyDataSetChanged()
    }

    fun setKnownContentIds(ids: Set<Int>) {
        knownContentIds = ids
    }

    fun getCurrentFolders(): List<UserArchFolderDto> = folders.toList()
    fun getCurrentFiles():   List<UserArchFisierDto> = files.toList()

    // ── Helpers ───────────────────────────────────────────────────

    private fun formatDate(iso: String): String = try {
        val sdf   = java.text.SimpleDateFormat("dd.MM.yyyy", java.util.Locale("ro"))
        val parse = java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", java.util.Locale.US)
        sdf.format(parse.parse(iso.take(19)) ?: java.util.Date())
    } catch (_: Exception) { "" }

    private fun extColor(ext: String?): Int = when (ext?.lowercase()) {
        "pdf"                   -> Color.parseColor("#DC2626")
        "docx", "doc"           -> Color.parseColor("#2563EB")
        "xlsx", "xls"           -> Color.parseColor("#16A34A")
        "jpg", "jpeg", "png"    -> Color.parseColor("#0891B2")
        else                    -> Color.parseColor("#667EEA")
    }
}