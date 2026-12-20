package com.aistudio.posparfum

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.ViewModelProvider
import com.aistudio.posparfum.presentation.t04.T04AppContainer
import com.aistudio.posparfum.presentation.t04.T04RootScreen
import com.aistudio.posparfum.presentation.t04.T04ViewModel
import com.aistudio.posparfum.presentation.theme.PosParfumTheme

class MainActivity : ComponentActivity() {

    private lateinit var viewModel: T04ViewModel

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val container = T04AppContainer(applicationContext)
        viewModel = ViewModelProvider(
            this,
            T04ViewModel.Factory(
                dependenciesLoader = container::openDependencies,
                onClose = container::close
            )
        )[T04ViewModel::class.java]

        setContent {
            PosParfumTheme {
                T04RootScreen(viewModel = viewModel)
            }
        }
    }
}
