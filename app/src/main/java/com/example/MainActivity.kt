package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.local.HisabDatabase
import com.example.data.local.SessionManager
import com.example.data.repo.HisabRepository
import com.example.ui.HisabApp
import com.example.ui.HisabViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val database = HisabDatabase.getInstance(applicationContext)
        val sessionManager = SessionManager(applicationContext)
        val repository = HisabRepository(database.hisabDao(), sessionManager)

        setContent {
            val viewModel: HisabViewModel = viewModel(
                factory = viewModelFactory {
                    initializer { HisabViewModel(repository) }
                }
            )
            HisabApp(viewModel = viewModel)
        }
    }
}
