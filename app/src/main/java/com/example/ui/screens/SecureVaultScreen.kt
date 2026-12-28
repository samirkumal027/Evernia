package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.theme.EverniaSuccess
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.everniaCardBorder
import org.json.JSONArray
import org.json.JSONObject
import java.security.KeyStore
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

data class VaultEntry(
    val id: String,
    val title: String,
    val category: String, // "Password" or "Note"
    val username: String,
    val secret: String,
    val extraNote: String,
    val updatedAt: Long = System.currentTimeMillis(),
)

private object KeystoreVaultStorage {
    private const val PREFS = "evernia_secure_vault_prefs"
    private const val KEY_BLOB = "vault_entries_gcm"
    private const val KEY_PIN_HASH = "vault_pin_hash"
    private const val KEY_PIN_SALT = "vault_pin_salt"
    private const val KEY_ALIAS = "evernia_vault_aes_key_v1"
    private const val ANDROID_KEYSTORE = "AndroidKeyStore"
    private const val TRANSFORMATION = "AES/GCM/NoPadding"

    private fun getOrCreateKey(): SecretKey {
        val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = ks.getKey(KEY_ALIAS, null) as? SecretKey
        if (existing != null) return existing
        val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        gen.init(spec)
        return gen.generateKey()
    }

    private fun encrypt(plain: String): String {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        val iv = Base64.encodeToString(cipher.iv, Base64.NO_WRAP)
        val ct = Base64.encodeToString(cipher.doFinal(plain.toByteArray(Charsets.UTF_8)), Base64.NO_WRAP)
        return "$iv:$ct"
    }

    private fun decrypt(blob: String): String? {
        return runCatching {
            val parts = blob.split(":", limit = 2)
            if (parts.size != 2) return null
            val iv = Base64.decode(parts[0], Base64.NO_WRAP)
            val ct = Base64.decode(parts[1], Base64.NO_WRAP)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(128, iv))
            String(cipher.doFinal(ct), Charsets.UTF_8)
        }.getOrNull()
    }

    fun loadEntries(context: Context): List<VaultEntry> {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_BLOB, null)
            ?: return emptyList()
        val json = decrypt(raw) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(json)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    add(
                        VaultEntry(
                            id = o.optString("id"),
                            title = o.optString("title"),
                            category = o.optString("category", "Password"),
                            username = o.optString("username"),
                            secret = o.optString("secret"),
                            extraNote = o.optString("extraNote"),
                            updatedAt = o.optLong("updatedAt", 0L),
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    fun saveEntries(context: Context, entries: List<VaultEntry>): Boolean {
        return runCatching {
            val arr = JSONArray()
            entries.forEach { e ->
                arr.put(
                    JSONObject().apply {
                        put("id", e.id)
                        put("title", e.title)
                        put("category", e.category)
                        put("username", e.username)
                        put("secret", e.secret)
                        put("extraNote", e.extraNote)
                        put("updatedAt", e.updatedAt)
                    }
                )
            }
            val encrypted = encrypt(arr.toString())
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY_BLOB, encrypted).apply()
            true
        }.getOrDefault(false)
    }

    fun hasPin(context: Context): Boolean =
        !context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_PIN_HASH, null).isNullOrBlank()

    private fun hashPin(pin: String, saltB64: String): String {
        val md = MessageDigest.getInstance("SHA-256")
        md.update(Base64.decode(saltB64, Base64.NO_WRAP))
        return Base64.encodeToString(md.digest(pin.toByteArray(Charsets.UTF_8)), Base64.NO_WRAP)
    }

    fun setPin(context: Context, pin: String) {
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val saltB64 = Base64.encodeToString(salt, Base64.NO_WRAP)
        val hash = hashPin(pin, saltB64)
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString(KEY_PIN_SALT, saltB64)
            .putString(KEY_PIN_HASH, hash)
            .apply()
    }

    fun verifyPin(context: Context, pin: String): Boolean {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val saltB64 = prefs.getString(KEY_PIN_SALT, null) ?: return false
        val expected = prefs.getString(KEY_PIN_HASH, null) ?: return false
        return MessageDigest.isEqual(
            hashPin(pin, saltB64).toByteArray(Charsets.UTF_8),
            expected.toByteArray(Charsets.UTF_8),
        )
    }

    fun clearPin(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .remove(KEY_PIN_SALT)
            .remove(KEY_PIN_HASH)
            .apply()
    }
}

private fun passwordStrengthScore(pw: String): Pair<Float, String> {
    if (pw.isEmpty()) return 0f to "Empty"
    var pts = 0
    if (pw.length >= 8) pts++
    if (pw.length >= 12) pts++
    if (pw.any { it.isUpperCase() } && pw.any { it.isLowerCase() }) pts++
    if (pw.any { it.isDigit() }) pts++
    if (pw.any { !it.isLetterOrDigit() }) pts++
    return when {
        pts <= 1 -> 0.25f to "Weak"
        pts <= 3 -> 0.55f to "Fair"
        pts == 4 -> 0.8f to "Strong"
        else -> 1f to "Very Strong"
    }
}

@Composable
fun SecureVaultTool() {
    val context = LocalContext.current
    var pinEnabled by remember { mutableStateOf(KeystoreVaultStorage.hasPin(context)) }
    var isUnlocked by remember { mutableStateOf(!pinEnabled) }
    var pinInput by remember { mutableStateOf("") }
    var pinError by remember { mutableStateOf<String?>(null) }

    var entries by remember(isUnlocked) {
        mutableStateOf(if (isUnlocked) KeystoreVaultStorage.loadEntries(context) else emptyList())
    }
    var search by remember { mutableStateOf("") }
    var filterCat by remember { mutableStateOf("All") }
    var revealedIds by remember { mutableStateOf(setOf<String>()) }
    var feedback by remember { mutableStateOf<String?>(null) }

    var showEditor by remember { mutableStateOf(false) }
    var editingEntry by remember { mutableStateOf<VaultEntry?>(null) }
    var showPinDialog by remember { mutableStateOf(false) }

    if (!isUnlocked) {
        Surface(
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = everniaCardBorder(1.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Icon(Icons.Filled.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(44.dp))
                Text("Encrypted Vault Locked", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text(
                    "Enter your 4–6 digit Vault PIN to decrypt your saved passwords & private notes on this device.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = pinInput,
                    onValueChange = { if (it.length <= 6 && it.all(Char::isDigit)) { pinInput = it; pinError = null } },
                    label = { Text("Vault PIN") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("vault_pin_unlock_input"),
                )
                pinError?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                Button(
                    onClick = {
                        if (KeystoreVaultStorage.verifyPin(context, pinInput)) {
                            isUnlocked = true
                            pinInput = ""
                            pinError = null
                        } else {
                            pinError = "Incorrect PIN. Try again."
                        }
                    },
                    enabled = pinInput.length >= 4,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("vault_unlock_button"),
                ) {
                    Icon(Icons.Filled.LockOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Unlock Vault")
                }
            }
        }
        return
    }

    val filtered = remember(entries, search, filterCat) {
        entries.filter { e ->
            (filterCat == "All" || e.category.equals(filterCat, ignoreCase = true)) &&
                (search.isBlank() || e.title.contains(search, true) || e.username.contains(search, true) || e.extraNote.contains(search, true))
        }.sortedByDescending { it.updatedAt }
    }

    fun copyToClipboard(label: String, value: String) {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText(label, value))
        feedback = "$label copied!"
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Security Banner
        Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(Icons.Filled.Shield, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(28.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("AES-GCM Encrypted Vault", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text(
                        "Stored encrypted with Android Keystore on this device — zero plaintext saved.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                    )
                }
                OutlinedButton(
                    onClick = { showPinDialog = true },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("vault_pin_settings_button"),
                ) {
                    Icon(if (pinEnabled) Icons.Filled.Lock else Icons.Filled.Key, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(if (pinEnabled) "PIN On" else "Set PIN")
                }
            }
        }

        // Actions
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            Button(
                onClick = { editingEntry = null; showEditor = true },
                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("vault_add_entry_button"),
            ) {
                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Add Password / Note")
            }
            if (pinEnabled) {
                OutlinedButton(
                    onClick = { isUnlocked = false; revealedIds = emptySet() },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Icon(Icons.Filled.Lock, contentDescription = "Lock vault", modifier = Modifier.size(18.dp))
                }
            }
        }

        OutlinedTextField(
            value = search,
            onValueChange = { search = it },
            placeholder = { Text("Search site, username, or note…") },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("vault_search_input"),
        )

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("All", "Password", "Note").forEach { cat ->
                FilterChip(
                    selected = filterCat == cat,
                    onClick = { filterCat = cat },
                    label = { Text(cat) },
                )
            }
        }

        feedback?.let {
            Text(it, style = MaterialTheme.typography.bodySmall, color = EverniaSuccess)
        }

        if (filtered.isEmpty()) {
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = everniaCardBorder(1.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Filled.Key, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text("No saved items yet", style = MaterialTheme.typography.titleMedium)
                    Text("Tap \"Add Password / Note\" to safely store your logins and private notes.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        } else {
            filtered.forEach { entry ->
                val isShown = entry.id in revealedIds
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = everniaCardBorder(1.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(entry.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    text = if (entry.category == "Password") entry.username.ifBlank { "Password entry" } else "Private Note",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            IconButton(onClick = {
                                revealedIds = if (isShown) revealedIds - entry.id else revealedIds + entry.id
                            }) {
                                Icon(if (isShown) Icons.Filled.VisibilityOff else Icons.Filled.Visibility, contentDescription = if (isShown) "Hide" else "Show")
                            }
                            IconButton(onClick = { copyToClipboard(entry.title, entry.secret) }) {
                                Icon(Icons.Filled.ContentCopy, contentDescription = "Copy secret")
                            }
                            IconButton(onClick = { editingEntry = entry; showEditor = true }) {
                                Icon(Icons.Filled.Edit, contentDescription = "Edit")
                            }
                            IconButton(onClick = {
                                val next = entries.filterNot { it.id == entry.id }
                                if (KeystoreVaultStorage.saveEntries(context, next)) {
                                    entries = next
                                    feedback = "Deleted \"${entry.title}\"."
                                }
                            }) {
                                Icon(Icons.Filled.Delete, contentDescription = "Delete", tint = MaterialTheme.colorScheme.error)
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHighest,
                            modifier = Modifier.fillMaxWidth().clickable {
                                revealedIds = if (isShown) revealedIds - entry.id else revealedIds + entry.id
                            },
                        ) {
                            Text(
                                text = if (isShown) entry.secret else "•".repeat(entry.secret.length.coerceIn(8, 18)),
                                style = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            )
                        }
                        if (entry.extraNote.isNotBlank() && isShown) {
                            Text(entry.extraNote, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (entry.category == "Password") {
                            val (score, label) = passwordStrengthScore(entry.secret)
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                LinearProgressIndicator(
                                    progress = { score },
                                    modifier = Modifier.weight(1f).height(4.dp),
                                )
                                Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showEditor) {
        var category by remember { mutableStateOf(editingEntry?.category ?: "Password") }
        var title by remember { mutableStateOf(editingEntry?.title.orEmpty()) }
        var username by remember { mutableStateOf(editingEntry?.username.orEmpty()) }
        var secret by remember { mutableStateOf(editingEntry?.secret.orEmpty()) }
        var extraNote by remember { mutableStateOf(editingEntry?.extraNote.orEmpty()) }
        val (strength, strengthLabel) = passwordStrengthScore(secret)

        AlertDialog(
            onDismissRequest = { showEditor = false },
            title = { Text(if (editingEntry == null) "New Vault Entry" else "Edit Vault Entry") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("Password", "Note").forEach { c ->
                            FilterChip(selected = category == c, onClick = { category = c }, label = { Text(c) })
                        }
                    }
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it.take(60) },
                        label = { Text(if (category == "Password") "App / Website Name" else "Note Title") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (category == "Password") {
                        OutlinedTextField(
                            value = username,
                            onValueChange = { username = it.take(80) },
                            label = { Text("Username / Email") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    OutlinedTextField(
                        value = secret,
                        onValueChange = { secret = it.take(1500) },
                        label = { Text(if (category == "Password") "Password" else "Private Note Content") },
                        minLines = if (category == "Note") 3 else 1,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (category == "Password" && secret.isNotEmpty()) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            LinearProgressIndicator(progress = { strength }, modifier = Modifier.weight(1f))
                            Text(strengthLabel, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                    if (category == "Password") {
                        OutlinedTextField(
                            value = extraNote,
                            onValueChange = { extraNote = it.take(300) },
                            label = { Text("Optional Recovery Note") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val item = VaultEntry(
                            id = editingEntry?.id ?: "v_${System.currentTimeMillis()}",
                            title = title.trim().ifBlank { "Untitled" },
                            category = category,
                            username = username.trim(),
                            secret = secret,
                            extraNote = extraNote.trim(),
                            updatedAt = System.currentTimeMillis(),
                        )
                        val next = listOf(item) + entries.filterNot { it.id == item.id }
                        if (KeystoreVaultStorage.saveEntries(context, next)) {
                            entries = next
                            feedback = "Saved encrypted!"
                        } else {
                            feedback = "Could not encrypt entry on this device."
                        }
                        showEditor = false
                    },
                    enabled = title.isNotBlank() && secret.isNotBlank(),
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showEditor = false }) { Text("Cancel") }
            },
        )
    }

    if (showPinDialog) {
        var newPin by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showPinDialog = false },
            title = { Text(if (pinEnabled) "Vault PIN Lock" else "Set Vault PIN") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Use a 4–6 digit PIN to lock your vault whenever you leave it.", style = MaterialTheme.typography.bodySmall)
                    OutlinedTextField(
                        value = newPin,
                        onValueChange = { if (it.length <= 6 && it.all(Char::isDigit)) newPin = it },
                        label = { Text("New 4–6 digit PIN") },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (pinEnabled) {
                        TextButton(onClick = {
                            KeystoreVaultStorage.clearPin(context)
                            pinEnabled = false
                            showPinDialog = false
                            feedback = "Vault PIN removed (data remains AES-GCM encrypted)."
                        }) {
                            Text("Remove PIN Lock", color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        KeystoreVaultStorage.setPin(context, newPin)
                        pinEnabled = true
                        showPinDialog = false
                        feedback = "Vault PIN lock enabled!"
                    },
                    enabled = newPin.length in 4..6,
                ) { Text("Save PIN") }
            },
            dismissButton = {
                TextButton(onClick = { showPinDialog = false }) { Text("Cancel") }
            },
        )
    }
}
