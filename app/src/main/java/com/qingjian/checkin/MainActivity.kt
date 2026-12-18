package com.qingjian.checkin

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.qingjian.checkin.ui.AppRoot
import com.qingjian.checkin.ui.MainViewModel
import com.qingjian.checkin.ui.theme.QingJianTheme

class MainActivity : ComponentActivity() {

    private val vm: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            QingJianTheme {
                AppRoot(vm)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        vm.onActivityResumed()
    }

    override fun onStop() {
        super.onStop()
        vm.onActivityStopped()
    }
}
