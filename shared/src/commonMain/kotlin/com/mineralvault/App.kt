package com.mineralvault

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.mineralvault.state.AppStore
import com.mineralvault.theme.MineralVaultTheme

@Composable
fun App() {
    val store = remember { AppStore() }
    val state by store.state.collectAsState()

    MineralVaultTheme {
        Surface(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "MineralVault (KMP)",
                    style = MaterialTheme.typography.headlineMedium
                )
                Text(
                    text = "Shared Counter: ${state.count}",
                    style = MaterialTheme.typography.bodyLarge
                )
                Button(
                    onClick = {
                        store.increment()
                    }
                ) {
                    Text("Increment")
                }
            }
        }
    }
}
