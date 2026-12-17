package com.engquest.app.ui.screens

import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.engquest.app.AppGraph
import com.engquest.app.data.MAX_PHOTOS
import com.engquest.app.data.PhotoPicks
import com.engquest.app.data.PhotoSend
import com.engquest.app.data.SendState
import com.engquest.app.data.Student
import com.engquest.app.data.compressPhoto
import com.engquest.app.domain.Material
import com.engquest.app.domain.Task
import com.engquest.app.domain.TaskState
import com.engquest.app.domain.plain
import com.engquest.app.ui.common.Btn
import com.engquest.app.ui.common.Card
import com.engquest.app.ui.common.ErrorText
import com.engquest.app.ui.common.Heading
import com.engquest.app.ui.common.Icons
import com.engquest.app.ui.common.Kind
import com.engquest.app.ui.common.Link
import com.engquest.app.ui.common.Note
import com.engquest.app.ui.common.StateChip
import com.engquest.app.ui.common.SureLink
import com.engquest.app.ui.theme.Corner
import com.engquest.app.ui.theme.LocalEq
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

/** A decoded picture no bigger than needed for a thumbnail or the full view. */
private fun decode(bytes: ByteArray, small: Boolean): ImageBitmap? =
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = if (small) 4 else 1 })?.asImageBitmap()

/** Pictures already fetched from the server, so opening a task again does not download them again. */
private val fetched = object : LinkedHashMap<Long, ByteArray>(16, 0.75f, true) {
    override fun removeEldestEntry(e: MutableMap.MutableEntry<Long, ByteArray>) = size > 12
}

/**
 * One task: what to do, the photos already sent, and the place to send new ones.
 * [onDirty] says whether picked photos would be lost when the sheet closes.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TaskSheet(graph: AppGraph, s: Student, t: Task, send: PhotoSend?, closed: Boolean, openFile: (Material) -> Unit, onDirty: (Boolean) -> Unit, onSent: () -> Unit, onPhoto: (Long) -> Unit, refresh: suspend () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val eq = LocalEq.current
    val picks = rememberSaveable(saver = PhotoPicks.Saver) { PhotoPicks() }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var cameraUri by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(picks.items.size) { onDirty(picks.items.isNotEmpty()) }

    fun add(uris: List<Uri>) { error = if (picks.add(uris.map { it.toString() }) > 0) "You can send $MAX_PHOTOS photos at most. The rest were left out." else null }
    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(MAX_PHOTOS)) { add(it) }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok -> cameraUri?.let { if (ok) add(listOf(Uri.parse(it))) } }

    Card {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            StateChip(t.state)
            Text(
                when (t.state) {
                    TaskState.TODO -> "Not sent yet."
                    TaskState.BACK -> "Your teacher sent this back. Fix it, then send new photos."
                    TaskState.SENDING -> if (send?.state == SendState.FAILED) "It could not be sent." else "Your photos go by themselves when you have internet."
                    TaskState.WAIT -> "Sent. Your teacher will check it."
                    TaskState.DONE -> "Checked. You are done with this task."
                },
                style = MaterialTheme.typography.bodyMedium, color = eq.ink, modifier = Modifier.weight(1f),
            )
            t.score?.let { Text(plain(it), style = MaterialTheme.typography.headlineMedium, color = eq.ink) }
        }
    }
    Spacer(Modifier.height(12.dp))
    if (t.file != null) Btn("Read the instructions", { openFile(t.file) }, kind = Kind.QUIET, icon = Icons.learn)
    else Note("No file for this task. Follow what your teacher said in class.")

    if (t.photos.isNotEmpty()) {
        Spacer(Modifier.height(20.dp))
        Heading("Your photos")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            t.photos.forEach { p ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    SentPhoto(graph, s, p.id, small = true, Modifier.size(100.dp).clip(Corner.button).clickable(onClickLabel = "Open photo") { onPhoto(p.id) })
                    if (t.state == TaskState.WAIT || t.state == TaskState.BACK) SureLink("Delete", "Tap again", {
                        scope.launch {
                            try { s.write("deleteMySubmission", mapOf("id" to p.id.toString())) } catch (e: com.engquest.app.data.ApiError) { error = if (e.message == "Already approved") "Your teacher already checked it, so it stays." else e.userMessage }
                            refresh()
                        }
                    })
                }
            }
        }
    }

    if (send != null) {
        if (send.state == SendState.FAILED) {
            Spacer(Modifier.height(12.dp))
            ErrorText(send.error)
            Btn("Try again", { scope.launch { graph.sendQueue.retry(send.id) } })
        }
        if (send.state != SendState.SENDING) SureLink("Remove these photos", "Tap again to remove", { scope.launch { graph.sendQueue.remove(send.id) } })
        return
    }
    if (t.state == TaskState.DONE) { ErrorText(error); return }
    Spacer(Modifier.height(20.dp))
    if (closed) { Note("Sending is closed for this semester. Your work so far is saved."); return }

    val again = t.photos.isNotEmpty()
    Heading(if (again) "Send new photos" else "Send your work")
    if (again) Text("New photos replace the ones you sent before.", style = MaterialTheme.typography.bodySmall, color = eq.muted, modifier = Modifier.padding(start = 4.dp, bottom = 8.dp))
    if (picks.items.isNotEmpty()) FlowRow(Modifier.testTag("picked"), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        picks.items.toList().forEach { u ->
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                PickedPhoto(u, Modifier.size(100.dp).clip(Corner.button))
                Link("Remove", { picks.remove(u); error = null }, danger = true, enabled = !busy)
            }
        }
    }
    Row(Modifier.padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Btn("Take a photo", {
            val f = File(context.cacheDir, "camera/${UUID.randomUUID()}.jpg").apply { parentFile?.mkdirs() }
            val u = FileProvider.getUriForFile(context, context.packageName + ".fileprovider", f)
            cameraUri = u.toString()
            runCatching { camera.launch(u) }.onFailure { error = "This phone has no camera app." }
        }, Modifier.weight(1f), Kind.QUIET, enabled = !busy && !picks.full, icon = Icons.camera)
        Btn("Choose photos", { gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }, Modifier.weight(1f), Kind.QUIET, enabled = !busy && !picks.full, icon = Icons.photos)
    }
    ErrorText(error)
    Spacer(Modifier.height(4.dp))
    val n = picks.items.size
    Btn(if (busy) "Getting your photos ready" else if (n == 0) "Send" else if (n == 1) "Send 1 photo" else "Send $n photos", {
        busy = true
        scope.launch {
            val files = withContext(Dispatchers.IO) {
                picks.items.toList().mapNotNull { u -> File(context.cacheDir, "picked/${UUID.randomUUID()}.jpg").takeIf { compressPhoto(context, Uri.parse(u), it) } }
            }
            if (files.isEmpty()) error = "These photos could not be opened. Please choose them again."
            else { graph.sendQueue.enqueue(s.profile, t.key, files); picks.clear(); onDirty(false); onSent() }
            busy = false
        }
    }, Modifier.testTag("send-button"), enabled = n > 0 && !busy)
}

@Composable
fun SentPhoto(graph: AppGraph, s: Student, id: Long, small: Boolean, modifier: Modifier) {
    val picture by produceState<Result<ImageBitmap>?>(null, id, small) {
        value = runCatching {
            val bytes = fetched[id] ?: graph.repo.myPhoto(s.profile, id).also { fetched[id] = it }
            withContext(Dispatchers.Default) { checkNotNull(decode(bytes, small)) }
        }
    }
    Picture(picture, small, modifier)
}

@Composable
private fun PickedPhoto(uri: String, modifier: Modifier) {
    val context = LocalContext.current
    val picture by produceState<Result<ImageBitmap>?>(null, uri) {
        value = withContext(Dispatchers.IO) {
            runCatching { checkNotNull(context.contentResolver.openInputStream(Uri.parse(uri))?.use { BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = 8 }) }).asImageBitmap() }
        }
    }
    Picture(picture, true, modifier)
}

@Composable
private fun Picture(p: Result<ImageBitmap>?, crop: Boolean, modifier: Modifier) = Box(modifier.background(LocalEq.current.fill), contentAlignment = Alignment.Center) {
    val img = p?.getOrNull()
    if (img != null) Image(img, "Photo of your work", Modifier.then(if (crop) Modifier.fillMaxSize() else Modifier.fillMaxWidth()), contentScale = if (crop) ContentScale.Crop else ContentScale.FillWidth)
    else Text(if (p == null) "Loading" else "Could not load", style = MaterialTheme.typography.labelSmall, color = LocalEq.current.muted)
}
