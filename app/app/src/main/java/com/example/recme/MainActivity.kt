package com.example.recme

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import com.recme.recorder.MainActivity as RecorderMainActivity

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        startActivity(Intent(this, RecorderMainActivity::class.java))
        finish()
    }
}
