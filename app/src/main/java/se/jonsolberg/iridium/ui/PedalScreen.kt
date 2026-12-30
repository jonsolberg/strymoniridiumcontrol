package se.jonsolberg.iridium.ui

import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.background
import androidx.compose.ui.geometry.Offset
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import se.jonsolberg.iridium.IridiumViewModel
import se.jonsolberg.iridium.model.Cc
import se.jonsolberg.iridium.model.Iridium
import se.jonsolberg.iridium.model.SyncState

@Composable
fun PedalScreen(vm: IridiumViewModel, onOpenSettings: () -> Unit) {
    val connected by vm.midi.connected.collectAsState()
    var showStore by rememberSaveable { mutableStateOf(false) }
    var showFav by rememberSaveable { mutableStateOf(false) }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val wide = maxWidth >= 720.dp
        // In landscape the whole pedal should fit the screen height.
        val faceMax = if (wide) (maxHeight - 40.dp) * (476f / 545f) else 560.dp
        if (wide) {
            Row(Modifier.fillMaxSize().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Column(Modifier.weight(1.1f).verticalScroll(rememberScrollState())) {
                    PedalFace(vm, faceMax, onFav = { showFav = true })
                }
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    ConnectionBanner(connected, onOpenSettings)
                    PresetBar(vm, onStore = { showStore = true })
                    LiveEditPanel(vm)
                }
            }
        } else {
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                ConnectionBanner(connected, onOpenSettings)
                PresetBar(vm, onStore = { showStore = true })
                PedalFace(vm, faceMax, onFav = { showFav = true })
                LiveEditPanel(vm)
            }
        }
    }

    if (showStore) {
        StoreDialog(vm, connected != null, onDismiss = { showStore = false })
    }
    if (showFav) {
        FavDialog(vm, connected != null, onDismiss = { showFav = false })
    }
}

@Composable
private fun ConnectionBanner(connected: String?, onOpenSettings: () -> Unit) {
    if (connected != null) return // status lives in Settings; keep the pedal on screen
    val bg = if (connected == null) Color(0xFF5A2A22) else Color(0xFF1F3A27)
    Row(
        Modifier
            .fillMaxWidth()
            .background(bg, RoundedCornerShape(10.dp))
            .clickable(onClick = onOpenSettings)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Led(if (connected == null) LedRed else LedGreen, on = true, size = 14.dp)
        Spacer(Modifier.width(10.dp))
        Text(
            if (connected == null) "Not connected to pedal — tap to choose a MIDI device"
            else "Connected: $connected",
            fontSize = 13.sp, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * The pedal top, laid out like the real Iridium. Positions and sizes are fractions of the
 * enclosure, measured from a photo of the pedal: the plate is almost square, DRIVE and LEVEL
 * sit in the top corners with the two mini toggles between them, MIDDLE and TREBLE a little
 * higher than BASS and ROOM, and FAV/ON with their LEDs above the footswitches.
 */
@Composable
fun PedalFace(vm: IridiumViewModel, maxWidth: Dp, onFav: () -> Unit) {
    val s = vm.sound
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        BoxWithConstraints(Modifier.widthIn(max = maxWidth).fillMaxWidth().aspectRatio(476f / 545f)) {
            val w = this.maxWidth
            val jackH = w * 0.032f
            val h = this.maxHeight - jackH
            fun Modifier.at(fx: Float, fy: Float, bw: Dp, bh: Dp) =
                this.offset(x = w * fx - bw / 2, y = jackH + h * fy - bh / 2).size(bw, bh)
            // text scales with the pedal (not with the phone's font size) and has a tight line height,
            // so the labels fit their slots however small the pedal is drawn
            val density = LocalDensity.current
            val label = with(density) { (w * 0.031f).toSp() }
            val small = with(density) { (w * 0.029f).toSp() }
            val knob = w * 0.195f
            val labelBox = w * 0.06f

            @Composable
            fun Label(text: String, fx: Float, fy: Float, bw: Dp = w * 0.22f, align: Alignment = Alignment.Center, size: androidx.compose.ui.unit.TextUnit = label, weight: FontWeight = FontWeight.SemiBold, color: Color = FaceText, onClick: (() -> Unit)? = null) {
                Box(
                    Modifier.at(fx, fy, bw, labelBox).then(
                        if (onClick != null) Modifier.clickable(interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, indication = null, onClick = onClick) else Modifier,
                    ),
                    contentAlignment = align,
                ) { Text(text, color = color, fontSize = size, lineHeight = size, fontWeight = weight, letterSpacing = with(density) { (w * 0.002f).toSp() }, maxLines = 1, softWrap = false) }
            }

            // jacks behind the pedal, then the enclosure
            Canvas(Modifier.fillMaxWidth().height(jackH * 1.6f)) { drawJacks(listOf(0.27f, 0.45f, 0.62f, 0.83f), size.width * 0.075f) }
            Box(
                Modifier.offset(y = jackH).fillMaxWidth().height(h)
                    .shadow(12.dp, RoundedCornerShape(w * 0.03f))
                    .brushedMetal(w * 0.03f),
            )

            // knobs
            val knobs = listOf(
                Triple("DRIVE", Cc.DRIVE, Offset(0.143f, 0.152f)), Triple("LEVEL", Cc.LEVEL, Offset(0.857f, 0.152f)),
                Triple("MIDDLE", Cc.MIDDLE, Offset(0.367f, 0.338f)), Triple("TREBLE", Cc.TREBLE, Offset(0.633f, 0.338f)),
                Triple("BASS", Cc.BASS, Offset(0.143f, 0.408f)), Triple("ROOM", Cc.ROOM, Offset(0.857f, 0.408f)),
            )
            val values = mapOf(Cc.DRIVE to s.drive, Cc.LEVEL to s.level, Cc.MIDDLE to s.middle, Cc.TREBLE to s.treble, Cc.BASS to s.bass, Cc.ROOM to s.room)
            knobs.forEach { (name, cc, pos) ->
                PedalKnob(name, values.getValue(cc), { vm.setValue(cc, it) }, Modifier.at(pos.x, pos.y, knob, knob), knob, showLabel = false)
                Label(name, pos.x, pos.y + 0.118f)
            }

            // AMP and CAB mini toggles with their position names outside them
            Label("AMP", 0.424f, 0.092f)
            Label("CAB", 0.553f, 0.092f)
            MiniToggle(s.amp - 1, { vm.setAmp(it + 1) }, Modifier.at(0.424f, 0.160f, w * 0.06f, w * 0.13f))
            MiniToggle(s.cabLetter, { vm.setCabLetter(it) }, Modifier.at(0.553f, 0.160f, w * 0.06f, w * 0.13f))
            Iridium.AMPS.forEachIndexed { i, n ->
                Label(n, 0.300f, 0.125f + i * 0.040f, bw = w * 0.13f, align = Alignment.CenterEnd, size = small,
                    weight = if (i == s.amp - 1) FontWeight.Bold else FontWeight.Normal,
                    color = if (i == s.amp - 1) FaceText else FaceTextDim) { vm.setAmp(i + 1) }
            }
            Iridium.CAB_LETTERS.forEachIndexed { i, n ->
                Label(n, 0.685f, 0.125f + i * 0.040f, bw = w * 0.06f, align = Alignment.CenterStart, size = small,
                    weight = if (i == s.cabLetter) FontWeight.Bold else FontWeight.Normal,
                    color = if (i == s.cabLetter) FaceText else FaceTextDim) { vm.setCabLetter(i) }
            }

            // FAV and ON: label, LED, footswitch
            Label("FAV", 0.178f, 0.606f)
            Label("ON", 0.822f, 0.606f)
            Led(LedRed, vm.favLit, Modifier.at(0.178f, 0.668f, w * 0.05f, w * 0.05f), size = w * 0.05f)
            Led(LedRed, vm.engaged, Modifier.at(0.822f, 0.668f, w * 0.05f, w * 0.05f), size = w * 0.05f)
            Stomp(vm::tapFav, Modifier.at(0.178f, 0.832f, w * 0.20f, w * 0.20f), onLongPress = onFav)
            Stomp(vm::toggleOn, Modifier.at(0.822f, 0.832f, w * 0.20f, w * 0.20f))

            // "amp & ir cab" between the footswitches
            Row(Modifier.at(0.5f, 0.690f, w * 0.42f, labelBox), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                Box(Modifier.width(w * 0.06f).height(1.dp).background(FaceText))
                Text("  amp & ir cab  ", color = FaceText, fontSize = small, lineHeight = small, maxLines = 1, softWrap = false)
                Box(Modifier.width(w * 0.06f).height(1.dp).background(FaceText))
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            (if (s.ampDisabled) "amp off" else Iridium.AMPS[s.amp - 1]) + " · cab " + Iridium.cabName(s.cab) + "   ·   hold FAV to store the favorite",
            color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp,
        )
    }
}

@Composable
private fun PresetBar(vm: IridiumViewModel, onStore: () -> Unit) {
    val p = vm.currentPreset
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
        Column(Modifier.padding(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { vm.step(-1) }) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Previous preset")
                }
                Box(
                    Modifier
                        .background(Color(0xFF0B0B0C), RoundedCornerShape(6.dp))
                        .border(1.dp, Color(0xFF333336), RoundedCornerShape(6.dp))
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                ) {
                    Text(
                        "%03d".format(vm.displayNumber(vm.current)),
                        color = LedRed, fontFamily = FontFamily.Monospace, fontSize = 26.sp, fontWeight = FontWeight.Bold,
                    )
                }
                IconButton(onClick = { vm.step(1) }) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Next preset")
                }
                Column(Modifier.weight(1f).padding(start = 4.dp)) {
                    Text(
                        p.name.ifEmpty { if (p.sound == null) "Empty slot" else "Untitled" },
                        fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                    val (txt, col) = when {
                        vm.isEdited -> "Modified" to SyncAmber
                        p.sync == SyncState.SYNCED -> "On pedal" to SyncGreen
                        p.sync == SyncState.EDITED -> "Not on pedal yet" to SyncAmber
                        else -> "Empty" to Color.Gray
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(8.dp).background(col, RoundedCornerShape(4.dp)))
                        Spacer(Modifier.width(6.dp))
                        Text(txt, fontSize = 12.sp, color = col)
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = onStore, modifier = Modifier.weight(1f)) { Text("Store") }
                if (vm.isEdited) {
                    OutlinedButton(onClick = vm::revert, modifier = Modifier.weight(1f)) { Text("Revert") }
                }
                OutlinedButton(onClick = vm::sendAll, modifier = Modifier.weight(1f)) { Text("Send all") }
            }
        }
    }
}

@Composable
private fun LiveEditPanel(vm: IridiumViewModel) {
    val s = vm.sound
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Live edit", style = MaterialTheme.typography.titleSmall)
            ChoiceRow("Room size", listOf("Small", "Medium", "Large"), s.roomSize - 1) { vm.setRoomSize(it + 1) }
            ChoiceRow("Cab set", listOf("Round", "Chime", "Punch"), s.cabFamily) { vm.setCabFamily(it) }
            Text(
                "Cab ${Iridium.cabName(s.cab)}: ${Iridium.CAB_DESCRIPTIONS[s.cab]}",
                fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            ChoiceRow("Amp", listOf("On", "Bypassed"), if (s.ampDisabled) 1 else 0) { vm.setAmpDisabled(it == 1) }
            Text(
                "${Iridium.AMPS[s.amp - 1].replaceFirstChar { it.uppercase() }} amp: ${Iridium.AMP_DESCRIPTIONS[s.amp - 1]}",
                fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            ChoiceRow("Volume pedal", listOf("Pre", "Post"), if (s.volumePost) 1 else 0) { vm.setVolumePost(it == 1) }
        }
    }
}

@Composable
fun ChoiceRow(label: String, options: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    Column {
        Text(label, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            options.forEachIndexed { i, o ->
                FilterChip(selected = i == selected, onClick = { onSelect(i) }, label = { Text(o, fontSize = 12.sp) })
            }
        }
    }
}

@Composable
private fun StoreDialog(vm: IridiumViewModel, connected: Boolean, onDismiss: () -> Unit) {
    var name by remember { mutableStateOf(vm.currentPreset.name) }
    var toPedal by remember { mutableStateOf(connected) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Store preset ${vm.displayNumber(vm.current)}") },
        text = {
            Column {
                OutlinedTextField(value = name, onValueChange = { name = it.take(40) }, label = { Text("Name") }, singleLine = true)
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = toPedal, onCheckedChange = { toPedal = it }, enabled = connected)
                    Text(if (connected) "Also save to the pedal" else "Connect a MIDI device to save to the pedal", fontSize = 13.sp)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                vm.storeCurrent(name, toPedal && connected)
                onDismiss()
            }) { Text("Store") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun FavDialog(vm: IridiumViewModel, connected: Boolean, onDismiss: () -> Unit) {
    val fav = vm.favorite
    var name by remember { mutableStateOf(fav?.name ?: "") }
    var toPedal by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("FAV sound") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    if (fav == null) "No FAV sound stored in the app yet."
                    else "Stored: ${fav.name.ifEmpty { "Untitled" }}\n${fav.sound.summary()}",
                    fontSize = 13.sp,
                )
                OutlinedTextField(value = name, onValueChange = { name = it.take(40) }, label = { Text("Name") }, singleLine = true)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = toPedal && connected, onCheckedChange = { toPedal = it }, enabled = connected)
                    Text(
                        if (connected) "Also write it to the pedal's FAV (experimental)" else "Connect to write it to the pedal",
                        fontSize = 13.sp,
                    )
                }
                Text(
                    "Stores the current knob settings as the favorite. It is included in the JSON backup (Settings).",
                    fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = {
                vm.storeFavorite(name, toPedal && connected)
                onDismiss()
            }) { Text("Store current as FAV") }
        },
        dismissButton = {
            Row {
                if (fav != null) {
                    TextButton(onClick = {
                        vm.recallFavorite()
                        onDismiss()
                    }) { Text("Load FAV") }
                }
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        },
    )
}
