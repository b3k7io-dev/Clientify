package com.clientify.ui.contacts

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import com.clientify.domain.model.Contact
import java.io.OutputStream

object CsvExporter {
    fun createExportIntent(): Intent {
        return Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "text/csv"
            putExtra(Intent.EXTRA_TITLE, "clientify_contacts.csv")
        }
    }

    fun writeCsv(context: Context, uri: Uri, contacts: List<Contact>) {
        context.contentResolver.openOutputStream(uri)?.use { stream ->
            stream.write("channel_title,contact_value,contact_type,status,notes,created_at\n".toByteArray())
            contacts.forEach { contact ->
                val line = "\"${contact.channelTitle.replace("\"", "\"\"")}\",\"${contact.contactValue.replace("\"", "\"\"")}\",\"${contact.contactType}\",\"${contact.status}\",\"${contact.notes.replace("\"", "\"\"")}\",${contact.createdAt}\n"
                stream.write(line.toByteArray())
            }
        }
    }
}
