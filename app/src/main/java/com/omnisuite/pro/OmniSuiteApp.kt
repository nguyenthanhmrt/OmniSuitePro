package com.omnisuite.pro

import android.app.Application
import com.omnisuite.pro.ai.AiAssistantEngine
import com.omnisuite.pro.data.BackupAndHistoryManager
import com.omnisuite.pro.data.FileRepository
import com.omnisuite.pro.data.StorageProManager
import com.omnisuite.pro.data.VaultManager

class OmniSuiteApp : Application() {
    lateinit var fileRepository: FileRepository
        private set
    lateinit var vaultManager: VaultManager
        private set
    lateinit var aiEngine: AiAssistantEngine
        private set
    lateinit var storagePro: StorageProManager
        private set
    lateinit var backupManager: BackupAndHistoryManager
        private set

    override fun onCreate() {
        super.onCreate()
        fileRepository = FileRepository(this)
        vaultManager = VaultManager(this)
        aiEngine = AiAssistantEngine(this)
        storagePro = StorageProManager(this)
        backupManager = BackupAndHistoryManager(this)
    }
}
