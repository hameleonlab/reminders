package ru.hameleonlab.reminders.ui

import androidx.compose.runtime.Composable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import ru.hameleonlab.reminders.AppContainer

@Composable
inline fun <reified VM : ViewModel> appViewModel(
    container: AppContainer,
    key: String? = null,
    noinline create: (AppContainer) -> VM
): VM = viewModel(
    key = key,
    factory = viewModelFactory {
        initializer<VM> { create(container) }
    }
)
