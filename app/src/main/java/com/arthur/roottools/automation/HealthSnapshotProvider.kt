package com.arthur.roottools.automation

import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.net.Uri
import android.os.Binder
import android.os.Bundle
import com.arthur.roottools.app.createHealthSnapshotRepository
import com.arthur.roottools.app.rootToolsContainer
import com.arthur.roottools.data.DeviceHealthSnapshotCodec
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking

/** DUMP-gated local read bridge. Device MCP separately enforces remote caller grants. */
class HealthSnapshotProvider : ContentProvider() {
    private val repository by lazy {
        requireNotNull(context).applicationContext.rootToolsContainer.createHealthSnapshotRepository()
    }

    override fun onCreate(): Boolean = true

    override fun call(method: String, arg: String?, extras: Bundle?): Bundle {
        val appContext = requireNotNull(context).applicationContext
        val callerUid = Binder.getCallingUid()
        if (!HealthSnapshotAccessPolicy.canRead(
                callerUid, appContext.applicationInfo.uid, method, arg,
                extras != null && !extras.isEmpty,
            )) throw SecurityException("Health snapshot access denied")
        // ContentProvider.call does not enforce readPermission uniformly; enforce it explicitly.
        if (callerUid != appContext.applicationInfo.uid) {
            appContext.enforceCallingOrSelfPermission("android.permission.DUMP", "Health snapshot requires DUMP")
        }
        val json = runBlocking(Dispatchers.IO) {
            DeviceHealthSnapshotCodec.encode(repository.snapshot()).toString()
        }
        check(json.toByteArray(Charsets.UTF_8).size <= 128 * 1024) { "Health snapshot exceeds bound" }
        return Bundle().apply { putString("json", json) }
    }

    override fun getType(uri: Uri): String? = null
    override fun query(uri: Uri, projection: Array<out String>?, selection: String?,
        selectionArgs: Array<out String>?, sortOrder: String?): Cursor? =
        throw UnsupportedOperationException("Use snapshot call")
    override fun insert(uri: Uri, values: ContentValues?): Uri? =
        throw UnsupportedOperationException("Health snapshot is read-only")
    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int =
        throw UnsupportedOperationException("Health snapshot is read-only")
    override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?): Int =
        throw UnsupportedOperationException("Health snapshot is read-only")
}

internal object HealthSnapshotAccessPolicy {
    fun canRead(callerUid: Int, appUid: Int, method: String, arg: String?, hasExtras: Boolean): Boolean =
        method == "snapshot" && arg == null && !hasExtras &&
            (callerUid == 0 || callerUid == 2000 || callerUid == appUid)
}
