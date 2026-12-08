package com.example.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.ApkInfo
import com.example.data.repository.ApkInfoRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface HomeUiState {
    data object Idle : HomeUiState
    data object Loading : HomeUiState
    data class Success(val apkInfo: ApkInfo) : HomeUiState
    data class Error(val message: String) : HomeUiState
}

class HomeViewModel(
    application: Application
) : AndroidViewModel(application) {

    private val repository = ApkInfoRepository(application)

    private val _uiState = MutableStateFlow<HomeUiState>(HomeUiState.Idle)
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    fun onApkSelected(uri: Uri) {
        viewModelScope.launch {
            _uiState.value = HomeUiState.Loading
            val result = repository.importAndParseApk(uri)
            _uiState.value = result.fold(
                onSuccess = { apkInfo -> HomeUiState.Success(apkInfo) },
                onFailure = { throwable ->
                    HomeUiState.Error(
                        throwable.message ?: "Failed to inspect the selected APK file."
                    )
                }
            )
        }
    }

    fun dismissError() {
        if (_uiState.value is HomeUiState.Error) {
            _uiState.value = HomeUiState.Idle
        }
    }
}
