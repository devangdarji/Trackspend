package com.ivy.legacy.backup

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import androidx.datastore.preferences.core.edit
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.ivy.base.threading.DispatchersProvider
import com.ivy.data.backup.BackupDataUseCase
import com.ivy.data.datastore.DatastoreKeys
import com.ivy.data.datastore.dataStore
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import timber.log.Timber
import java.time.Instant
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

@HiltWorker
class LocalAutoBackupWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted params: WorkerParameters,
    private val backupDataUseCase: BackupDataUseCase,
    private val dispatchers: DispatchersProvider,
) : CoroutineWorker(appContext, params) {

    companion object {
        private const val BACKUP_PREFIX = "TrackspendAutoBackup_"
        private const val BACKUP_SUFFIX = ".zip"
        private const val MAX_BACKUPS_TO_KEEP = 7
    }

    @Suppress("TooGenericExceptionCaught")
    override suspend fun doWork(): Result = withContext(dispatchers.io) {
        try {
            val prefs = applicationContext.dataStore.data.first()
            val treeUriString = prefs[DatastoreKeys.LOCAL_BACKUP_TREE_URI]
                ?: return@withContext Result.success()

            val treeUri = Uri.parse(treeUriString)
            val parentDocId = DocumentsContract.getTreeDocumentId(treeUri)
            val parentDocUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, parentDocId)

            val timestamp = LocalDateTime.now()
                .format(DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm"))
            val fileName = "$BACKUP_PREFIX$timestamp$BACKUP_SUFFIX"

            val createdDocUri = DocumentsContract.createDocument(
                applicationContext.contentResolver,
                parentDocUri,
                "application/zip",
                fileName
            ) ?: return@withContext Result.retry()

            applicationContext.contentResolver.openOutputStream(createdDocUri, "w")?.use { out ->
                backupDataUseCase.exportToZipOutputStream(out)
            } ?: return@withContext Result.retry()

            pruneOldBackups(treeUri, parentDocId)

            applicationContext.dataStore.edit {
                it[DatastoreKeys.LOCAL_AUTO_BACKUP_LAST_EPOCH_SEC] = Instant.now().epochSecond
            }

            Result.success()
        } catch (e: Exception) {
            Timber.e(e, "Local auto-backup failed")
            Result.failure()
        }
    }

    @Suppress("TooGenericExceptionCaught")
    private fun pruneOldBackups(treeUri: Uri, parentDocId: String) {
        try {
            val backups = listAutoBackups(treeUri, parentDocId)
            backups.sortedByDescending { it.second }
                .drop(MAX_BACKUPS_TO_KEEP)
                .forEach { (docId, _) ->
                    val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
                    DocumentsContract.deleteDocument(applicationContext.contentResolver, docUri)
                }
        } catch (e: Exception) {
            Timber.w(e, "Failed to prune old local backups")
        }
    }

    private fun listAutoBackups(treeUri: Uri, parentDocId: String): List<Pair<String, Long>> {
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocId)
        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_LAST_MODIFIED,
        )
        val backups = mutableListOf<Pair<String, Long>>()
        val cursor = applicationContext.contentResolver.query(
            childrenUri,
            projection,
            null,
            null,
            null
        ) ?: return emptyList()
        cursor.use {
            val idCol = it.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
            val nameCol = it.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
            val modCol = it.getColumnIndex(DocumentsContract.Document.COLUMN_LAST_MODIFIED)
            while (it.moveToNext()) {
                val name = if (nameCol >= 0) it.getString(nameCol) else null
                val isAutoBackup = name != null &&
                    name.startsWith(BACKUP_PREFIX) &&
                    name.endsWith(BACKUP_SUFFIX)
                if (!isAutoBackup) continue
                val docId = it.getString(idCol)
                val modified = if (modCol >= 0) it.getLong(modCol) else 0L
                backups.add(docId to modified)
            }
        }
        return backups
    }
}
