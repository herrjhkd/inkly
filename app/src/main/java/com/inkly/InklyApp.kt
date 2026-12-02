package com.inkly

import android.app.Application
import com.inkly.data.AppDatabase
import com.inkly.data.NoteRepository
import com.inkly.util.EncryptionManager

class InklyApp : Application() {
    val database: AppDatabase by lazy { AppDatabase.get(this) }
    val repository: NoteRepository by lazy { NoteRepository(this, database) }
    val crypto: EncryptionManager by lazy { EncryptionManager(this) }
}
