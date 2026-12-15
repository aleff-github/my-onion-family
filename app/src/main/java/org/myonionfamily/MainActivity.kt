// SPDX-License-Identifier: GPL-3.0-only
package org.myonionfamily

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.ViewModelProvider
import org.myonionfamily.ui.HomeScreen
import org.myonionfamily.ui.HomeViewModel
import org.myonionfamily.ui.MyOnionFamilyTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val model = ViewModelProvider(this)[HomeViewModel::class.java]
        setContent {
            MyOnionFamilyTheme {
                HomeScreen(model)
            }
        }
    }
}
