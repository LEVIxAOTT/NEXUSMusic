package com.nexusmusic.player.feature.update

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import com.nexusmusic.player.data.update.AppUpdateRepository
import com.nexusmusic.player.data.update.UpdateUiState
import kotlinx.coroutines.flow.StateFlow
import java.io.File

class AppUpdateViewModel(application: Application) :
    AndroidViewModel(application) {

    private val repository = AppUpdateRepository.get(application)

    val state: StateFlow<UpdateUiState> = repository.state

    fun checkIfStale() = repository.checkForUpdates(force = false)
    fun checkNow() = repository.checkForUpdates(force = true)
    fun download() = repository.download()
    fun cancel() = repository.cancelDownload()
    fun showDetail(text: String) = repository.showDetail(text)

    fun prepareInstall(onVerified: (File) -> Unit) =
        repository.prepareInstall(onVerified)
}