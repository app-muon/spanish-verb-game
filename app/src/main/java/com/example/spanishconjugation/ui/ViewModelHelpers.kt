package com.example.spanishconjugation.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.savedstate.SavedStateRegistryOwner
import com.example.spanishconjugation.SpanishConjugationApp
import com.example.spanishconjugation.viewmodel.AppViewModelFactory

@Composable
inline fun <reified VM : ViewModel> appViewModel(): VM {
    val context = LocalContext.current
    val app = context.applicationContext as SpanishConjugationApp
    val viewModelStoreOwner = checkNotNull(LocalViewModelStoreOwner.current)
    val savedStateOwner = viewModelStoreOwner as SavedStateRegistryOwner
    return viewModel(
        viewModelStoreOwner = viewModelStoreOwner,
        factory = AppViewModelFactory(app, savedStateOwner)
    )
}
