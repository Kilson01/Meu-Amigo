
package com.grandemeuamigo.agente

import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.work.*
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.*
import com.google.firebase.storage.FirebaseStorage
import kotlinx.coroutines.*
import kotlinx.coroutines.tasks.await
import java.util.UUID
import java.util.concurrent.TimeUnit

class MainActivity : AppCompatActivity() {

    private lateinit var auth: FirebaseAuth
    private lateinit var status: TextView
    private lateinit var requestsText: TextView

    private var requestRef: DatabaseReference? = null
    private var currentRequestId: String? = null

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    private val mediaPicker = registerForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(20)
    ) { uris ->
        val requestId = currentRequestId

        if (requestId == null) {
            show("Não existe pedido selecionado.")
        } else if (uris.isEmpty()) {
            show("Nenhum ficheiro foi selecionado.")
        } else {
            scope.launch {
                uploadSelectedMedia(requestId, uris)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        FirebaseApp.initializeApp(this)
        auth = FirebaseAuth.getInstance()

        buildUi()
        attachRequests()
    }

    private fun buildUi() {
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(36, 32, 36, 32)
        }

        val title = TextView(this).apply {
            text = "Grande Meu Amigo\nAGENTE"
            textSize = 25f
        }

        val info = TextView(this).apply {
            text = "O proprietário controla quando sincronizar e escolhe pessoalmente cada fotografia ou vídeo que deseja partilhar."
            textSize = 15f
            setPadding(0, 16, 0, 16)
        }

        val email = EditText(this).apply {
            hint = "Email"
            isSingleLine = true
        }

        val password = EditText(this).apply {
            hint = "Palavra-passe"
            inputType = 129
            isSingleLine = true
        }

        status = TextView(this).apply {
            text = "Estado: pronto"
            setPadding(0, 12, 0, 12)
        }

        requestsText = TextView(this).apply {
            text = "Pedidos de partilha: nenhum"
            setPadding(0, 12, 0, 12)
        }

        layout.addView(title)
        layout.addView(info)
        layout.addView(email)
        layout.addView(password)

        layout.addView(button("Entrar") {
            val e = email.text.toString().trim()
            val p = password.text.toString()

            if (e.isBlank() || p.isBlank()) {
                show("Introduz email e palavra-passe.")
            } else {
                auth.signInWithEmailAndPassword(e, p)
                    .addOnSuccessListener {
                        attachRequests()
                        show("Sessão iniciada.")
                    }
                    .addOnFailureListener {
                        show("Falha no acesso: ${it.localizedMessage}")
                    }
            }
        })

        layout.addView(button("Criar conta") {
            val e = email.text.toString().trim()
            val p = password.text.toString()

            if (e.isBlank() || p.length < 6) {
                show("Usa um email válido e palavra-passe com 6 ou mais caracteres.")
            } else {
                auth.createUserWithEmailAndPassword(e, p)
                    .addOnSuccessListener {
                        attachRequests()
                        show("Conta criada.")
                    }
                    .addOnFailureListener {
                        show("Não foi possível criar conta: ${it.localizedMessage}")
                    }
            }
        })

        layout.addView(button("Ativar sincronização técnica") {
            startSync()
        })

        layout.addView(button("Sincronizar agora") {
            enqueueSync()
        })

        layout.addView(button("Verificar pedidos de partilha") {
            attachRequests()
            show("Pedidos atualizados.")
        })

        layout.addView(requestsText)

        layout.addView(button("Escolher fotos/vídeos do pedido") {
            if (currentRequestId == null) {
                show("Não há pedido pendente.")
            } else {
                mediaPicker.launch(
                    androidx.activity.result.PickVisualMediaRequest.Builder()
                        .setMediaType(
                            ActivityResultContracts.PickVisualMedia.ImageAndVideo
                        )
                        .build()
                )
            }
        })

        layout.addView(button("Ativar administração Android") {
            requestDeviceAdmin()
        })

        layout.addView(button("Parar sincronização") {
            WorkManager.getInstance(this)
                .cancelUniqueWork(WORK_NAME)

            show("Sincronização parada.")
        })

        layout.addView(button("Terminar sessão") {
            WorkManager.getInstance(this)
                .cancelUniqueWork(WORK_NAME)

            requestRef?.removeEventListener(requestListener)
            requestRef = null

            auth.signOut()
            currentRequestId = null

            requestsText.text = "Pedidos de partilha: nenhum"
            show("Sessão terminada.")
        })

        layout.addView(button("Definições de permissões Android") {
            startActivity(
                Intent(
                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.parse("package:$packageName")
                )
            )
        })

        layout.addView(status)

        setContentView(
            android.widget.ScrollView(this).apply {
                addView(layout)
            }
        )
    }

    private fun button(
        label: String,
        action: () -> Unit
    ) = Button(this).apply {
        text = label
        isAllCaps = false
        setOnClickListener {
            action()
        }
    }

    private fun show(message: String) {
        status.text = "Estado: $message"
    }

    private fun startSync() {
        if (auth.currentUser == null) {
            show("Inicia sessão primeiro.")
            return
        }

        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

        val req = PeriodicWorkRequestBuilder<SincronizadorRemoto>(
            15,
            TimeUnit.MINUTES
        )
            .setConstraints(constraints)
            .build()

        WorkManager.getInstance(this).enqueueUniquePeriodicWork(
            WORK_NAME,
            ExistingPeriodicWorkPolicy.REPLACE,
            req
        )

        show("Sincronização automática ativada; o Android pode atrasar a execução.")
    }

    private fun enqueueSync() {
        if (auth.currentUser == null) {
            show("Inicia sessão primeiro.")
            return
        }

        val req = OneTimeWorkRequestBuilder<SincronizadorRemoto>()
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build()
            )
            .build()

        WorkManager.getInstance(this).enqueue(req)

        show("Sincronização solicitada.")
    }

    private fun requestDeviceAdmin() {
        val component = ComponentName(
            this,
            MeuAdminReceiver::class.java
        )

        val manager = getSystemService(
            Context.DEVICE_POLICY_SERVICE
        ) as DevicePolicyManager

        if (manager.isAdminActive(component)) {
            show("Administrador Android já está ativo neste aparelho.")
        } else {
            startActivity(
                Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN).apply {
                    putExtra(
                        DevicePolicyManager.EXTRA_DEVICE_ADMIN,
                        component
                    )

                    putExtra(
                        DevicePolicyManager.EXTRA_ADD_EXPLANATION,
                        "O proprietário pode ativar ou cancelar esta permissão no ecrã oficial do Android."
                    )
                }
            )
        }
    }

    private val requestListener = object : ValueEventListener {

        override fun onDataChange(snapshot: DataSnapshot) {
            val pending = snapshot.children.firstOrNull {
                it.child("status").getValue(String::class.java) == "pending"
            }

            currentRequestId = pending?.key

            requestsText.text =
                if (pending == null) {
                    "Pedidos de partilha: nenhum pedido pendente"
                } else {
                    "Pedido pendente: ${pending.key}\nO ADM pediu uma partilha. Só continua se reconheceres e autorizares o pedido."
                }
        }

        override fun onCancelled(error: DatabaseError) {
            show("Não foi possível consultar pedidos: ${error.message}")
        }
    }

    private fun attachRequests() {
        val user = auth.currentUser ?: return

        val id = Settings.Secure.getString(
            contentResolver,
            Settings.Secure.ANDROID_ID
        ) ?: "android-device"

        val ref = FirebaseDatabase.getInstance()
            .reference
            .child("users")
            .child(user.uid)
            .child("devices")
            .child(id)
            .child("shareRequests")

        requestRef?.removeEventListener(requestListener)

        requestRef = ref

        ref.orderByChild("status")
            .equalTo("pending")
            .addValueEventListener(requestListener)
    }

    private suspend fun uploadSelectedMedia(
        requestId: String,
        uris: List<Uri>
    ) {
        val user = auth.currentUser ?: run {
            show("Sessão terminada.")
            return
        }

        val deviceId = Settings.Secure.getString(
            contentResolver,
            Settings.Secure.ANDROID_ID
        ) ?: "android-device"

        val request = FirebaseDatabase.getInstance()
            .reference
            .child("users")
            .child(user.uid)
            .child("devices")
            .child(deviceId)
            .child("shareRequests")
            .child(requestId)

        try {
            withContext(Dispatchers.IO) {

                val records = mutableListOf<Map<String, String>>()

                uris.forEach { uri ->

                    val mime = contentResolver.getType(uri)
                        ?: "application/octet-stream"

                    if (!mime.startsWith("image/") &&
                        !mime.startsWith("video/")
                    ) {
                        return@forEach
                    }

                    val fileId = UUID.randomUUID().toString()

                    val ext = mime.substringAfter("/", "bin")
                        .replace(Regex("[^A-Za-z0-9]"), "")

                    val path =
                        "users/${user.uid}/devices/$deviceId/media/$fileId.$ext"

                    val ref = FirebaseStorage.getInstance()
                        .reference
                        .child(path)

                    ref.putFile(uri).await()

                    val url = ref.downloadUrl.await().toString()

                    records.add(
                        mapOf(
                            "name" to fileId,
                            "type" to mime,
                            "url" to url,
                            "storagePath" to path
                        )
                    )
                }

                FirebaseDatabase.getInstance()
                    .reference
                    .child("users")
                    .child(user.uid)
                    .child("devices")
                    .child(deviceId)
                    .child("sharedMedia")
                    .child(requestId)
                    .setValue(records)
                    .await()

                request.child("status")
                    .setValue("completed")
                    .await()

                request.child("completedAt")
                    .setValue(ServerValue.TIMESTAMP)
                    .await()
            }

            currentRequestId = null

            show("Partilha concluída: ${uris.size} item(ns) selecionado(s).")

        } catch (e: Exception) {
            show("Falha ao enviar os ficheiros: ${e.localizedMessage}")
        }
    }

    override fun onDestroy() {
        requestRef?.removeEventListener(requestListener)
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val WORK_NAME = "grande_meu_amigo_sync"
    }
}
