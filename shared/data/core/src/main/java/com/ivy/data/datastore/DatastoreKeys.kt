package com.ivy.data.datastore

import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey

object DatastoreKeys {
    val LOCAL_BACKUP_TREE_URI = stringPreferencesKey("local_backup_tree_uri")
    val LOCAL_AUTO_BACKUP_ENABLED = booleanPreferencesKey("local_auto_backup_enabled")
    val LOCAL_AUTO_BACKUP_LAST_EPOCH_SEC = longPreferencesKey("local_auto_backup_last_epoch_sec")
    val AUTO_LOCK_TIMEOUT_SEC = intPreferencesKey("auto_lock_timeout_sec")

    fun ivyFeature(key: String): Preferences.Key<Boolean> {
        return booleanPreferencesKey("feature_$key")
    }
}
