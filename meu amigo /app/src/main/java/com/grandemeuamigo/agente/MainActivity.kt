package com.grandemeuamigo.agente

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import java.util.concurrent.TimeUnit

class MainActivity : AppCompatActivity() {
    private lateinit var auth: FirebaseAuth
    private lateinit var status: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        FirebaseApp.initializeApp(this)
        auth = FirebaseAuth.getInstance()
        construirInterface()
        pedirPermissaoNotificacao()
    }

    private fun construirInterface() {
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(40, 48, 40, 32)
        }
        val titulo = TextView(this).apply {
            text = "Grande Meu Amigo"
            textSize = 25f
        }
        val explicacao = TextView(this).apply {
            text = "Agente de sincronização do estado básico deste dispositivo. A sincronização só começa depois de iniciares sessão e tocares no botão."
            textSize = 15f
            setPadding(0, 16, 0, 24)
        }
        val email = EditText(this).apply {
            hint = "Email da conta autorizada"
            inputType = 33
        }
        val password = EditText(this).apply {
            hint = "Palavra-passe"
            inputType = 129
        }
        status = TextView(this).apply {
            text = "Estado: não ligado"
            textSize = 15f
            setPadding(0, 20, 0, 20)
        }
        val login = Button(this).apply {
            text = "Entrar"
            setOnClickListener {
                val e = email.text.toString().trim()
                val p = password.text.toString()
                if (e.isBlank() || p.isBlank()) {
                    status.text = "Introduz o email e a palavra-passe."
                } else {
                    auth.signInWithEmailAndPassword(e, p)
                        .addOnSuccessListener { status.text = "Sessão iniciada. Podes ativar a sincronização." }
                        .addOnFailureListener { status.text = "Falha no acesso: ${it.localizedMessage}" }
                }
            }
        }
        val start = Button(this).apply {
            text = "Ativar sincronização"
            setOnClickListener {
                if (auth.currentUser == null) {
                    status.text = "Primeiro inicia sessão."
                } else {
                    val request = PeriodicWorkRequestBuilder<SincronizadorRemoto>(
                        15, TimeUnit.MINUTES
                    ).build()
                    WorkManager.getInstance(this@MainActivity).enqueueUniquePeriodicWork(
                        SincronizadorRemoto.WORK_NAME,
                        ExistingPeriodicWorkPolicy.UPDATE,
                        request
                    )
                    status.text = "Sincronização ativada. O Android executa-a periodicamente (intervalo mínimo de 15 minutos)."
                }
            }
        }
        val stop = Button(this).apply {
            text = "Parar sincronização"
            setOnClickListener {
                WorkManager.getInstance(this@MainActivity)
                    .cancelUniqueWork(SincronizadorRemoto.WORK_NAME)
                status.text = "Sincronização parada."
            }
        }
        val logout = Button(this).apply {
            text = "Terminar sessão"
            setOnClickListener {
                WorkManager.getInstance(this@MainActivity)
                    .cancelUniqueWork(SincronizadorRemoto.WORK_NAME)
                auth.signOut()
                status.text = "Sessão terminada e sincronização parada."
            }
        }
        layout.addView(titulo)
        layout.addView(explicacao)
        layout.addView(email)
        layout.addView(password)
        layout.addView(login)
        layout.addView(start)
        layout.addView(stop)
        layout.addView(logout)
        layout.addView(status)
        setContentView(layout)
    }

    private fun pedirPermissaoNotificacao() {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) {
            ActivityCompat.requestPermissions(
                this, arrayOf(Manifest.permission.POST_NOTIFICATIONS), 100
            )
        }
    }
}
