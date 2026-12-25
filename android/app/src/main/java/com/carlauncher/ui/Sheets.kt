package com.carlauncher.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

data class AppEntry(val label: String, val pkg: String, val icon: ImageBitmap?)

@Composable
fun SheetHost(ctl: Ctl, apps: List<AppEntry>, v: View) {
    val p = LocalPal.current; val t = LocalStr.current
    if (ctl.sheet == Sheet.NONE) return
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = .6f)).tap { ctl.sheet = Sheet.NONE }, contentAlignment = Alignment.Center) {
        Column(Modifier.width(1000.dp).fillMaxHeight(0.86f).clip(RoundedCornerShape(28.dp)).background(p.card).border(1.dp, p.line, RoundedCornerShape(28.dp))
            .tap { }.padding(24.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                val title = when (ctl.sheet) { Sheet.APPS -> t.apps; Sheet.SETTINGS -> t.settings; Sheet.MUSIC -> t.music; Sheet.PICK_CARPLAY -> "${t.pickApp} · ${t.carplay}"; Sheet.PICK_MAPS -> "${t.pickApp} · ${t.maps}"; Sheet.ACCEL -> "${v.accLabel} ${t.kmh}"; Sheet.OIL -> t.maint; else -> "" }
                T(title, 24.sp, weight = FontWeight.Bold)
                Spacer(Modifier.weight(1f))
                Box(Modifier.size(48.dp).clip(CircleShape).background(p.card2).tap { ctl.sheet = Sheet.NONE }, contentAlignment = Alignment.Center) { Icon(Ico.CLOSE, p.txt, 22.dp, stroke = 2f) }
            }
            Spacer(Modifier.height(16.dp))
            when (ctl.sheet) {
                Sheet.APPS -> AppsGrid(apps) { ctl.sheet = Sheet.NONE; ctl.launchPkg(it.pkg) }
                Sheet.PICK_CARPLAY -> AppsGrid(apps) { ctl.prefs.setCarplayPackage(it.pkg); ctl.sheet = Sheet.NONE }
                Sheet.PICK_MAPS -> AppsGrid(apps) { ctl.prefs.setMapsPackage(it.pkg); ctl.sheet = Sheet.NONE }
                Sheet.SETTINGS -> SettingsBody(ctl, v)
                Sheet.MUSIC -> MusicBody(ctl)
                Sheet.ACCEL -> AccelBody(ctl, v)
                Sheet.OIL -> OilBody(ctl, v)
                else -> {}
            }
        }
    }
}

@Composable
private fun AppsGrid(apps: List<AppEntry>, onPick: (AppEntry) -> Unit) {
    val p = LocalPal.current
    LazyVerticalGrid(GridCells.Fixed(6), verticalArrangement = Arrangement.spacedBy(14.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        items(apps, key = { it.pkg }) { a ->
            Column(Modifier.height(130.dp).clip(RoundedCornerShape(20.dp)).background(p.card2).tap { onPick(a) }.padding(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                if (a.icon != null) Image(a.icon, null, Modifier.size(60.dp))
                else Box(Modifier.size(60.dp).clip(RoundedCornerShape(16.dp)).background(p.acc), contentAlignment = Alignment.Center) { T(a.label.removePrefix("ال").take(1), 26.sp, p.onAcc, weight = FontWeight.Bold) }
                Spacer(Modifier.height(8.dp)); T(a.label, 14.sp)
            }
        }
    }
}

@Composable
internal fun Row2(label: String, content: @Composable () -> Unit) {
    val p = LocalPal.current
    Row(Modifier.fillMaxWidth().heightIn(min = 68.dp).clip(RoundedCornerShape(18.dp)).background(p.card2).padding(horizontal = 18.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        T(label, 16.sp); Spacer(Modifier.weight(1f)); content()
    }
}

@Composable
private fun Drop(current: String, options: List<String>, onPick: (Int) -> Unit) {
    val p = LocalPal.current
    var open by remember { mutableStateOf(false) }
    Box {
        Row(Modifier.height(48.dp).widthIn(min = 220.dp).clip(RoundedCornerShape(12.dp)).background(p.line).tap { open = true }.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            T(current, 16.sp, weight = FontWeight.Medium); Spacer(Modifier.weight(1f)); T("▾", 16.sp, p.mut)
        }
        DropdownMenu(open, { open = false }, Modifier.background(p.card2)) {
            options.forEachIndexed { i, o -> DropdownMenuItem(text = { T(o, 17.sp) }, onClick = { open = false; onPick(i) }) }
        }
    }
}

@Composable
internal fun Stepper(value: String, onMinus: () -> Unit, onPlus: () -> Unit) {
    val p = LocalPal.current
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(48.dp).clip(RoundedCornerShape(12.dp)).background(p.line).tap(onClick = onMinus), contentAlignment = Alignment.Center) { T("−", 22.sp) }
        Ltr { T(value, 20.sp, weight = FontWeight.Bold, modifier = Modifier.widthIn(min = 64.dp).padding(horizontal = 12.dp)) }
        Box(Modifier.size(48.dp).clip(RoundedCornerShape(12.dp)).background(p.line).tap(onClick = onPlus), contentAlignment = Alignment.Center) { T("+", 22.sp) }
    }
}

@Composable
private fun Sw(on: Boolean, set: (Boolean) -> Unit) {
    val p = LocalPal.current
    Switch(on, set, colors = SwitchDefaults.colors(checkedTrackColor = p.acc, checkedThumbColor = Color.White, uncheckedTrackColor = p.line, uncheckedThumbColor = p.mut, uncheckedBorderColor = p.line))
}

@Composable
internal fun Btn(label: String, onClick: () -> Unit) {
    val p = LocalPal.current
    Box(Modifier.height(48.dp).clip(RoundedCornerShape(12.dp)).background(p.acc).tap(onClick = onClick).padding(horizontal = 18.dp), contentAlignment = Alignment.Center) { T(label, 15.sp, p.onAcc, weight = FontWeight.Bold) }
}

@Composable
private fun SettingsBody(ctl: Ctl, v: View) {
    val p = LocalPal.current; val t = LocalStr.current; val pr = ctl.prefs
    val l = LAYOUTS[pr.layout]
    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item { BrightCard(ctl, Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(p.card2)) }
        item { Row2(t.autoB) { Sw(pr.autoBright) { pr.setAutoBrightOn(it); ctl.overridePhaseStart = -1 } } }
        item { Row2(t.layout) { Drop("${pr.layout + 1} · ${if (t.ar) l.ar else l.en}", LAYOUTS.mapIndexed { i, x -> "${i + 1} · ${if (t.ar) x.ar else x.en}" }) { pr.setLayoutIdx(it) } } }
        item {
            Row2(t.accent) {
                val cur = if (pr.accent >= 0) pr.accent else l.accent
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    ACCENTS.forEachIndexed { i, a ->
                        Box(Modifier.size(40.dp).clip(CircleShape).background(a.color).then(if (i == cur) Modifier.border(3.dp, p.txt, CircleShape) else Modifier).tap { pr.setAccentIdx(i) })
                    }
                }
            }
        }
        item {
            Row2(t.background) {
                val cur = if (pr.background >= 0) pr.background else l.bg
                Drop(if (t.ar) BGS[cur].ar else BGS[cur].en, BGS.map { if (t.ar) it.ar else it.en }) { pr.setBackgroundIdx(it) }
            }
        }
        item { Row2(t.autoTheme) { Sw(pr.autoTheme) { pr.setAutoThemeOn(it) } } }
        item { Row2(t.language) { LangToggle(ctl) } }
        item {
            Row2(t.fontSize) {
                val steps = listOf(0.9f, 1f, 1.12f, 1.25f, 1.4f)
                val cur = steps.indices.minByOrNull { kotlin.math.abs(steps[it] - pr.fontScale) } ?: 1
                Drop(t.fontSizes[cur], t.fontSizes) { pr.setFontScaleV(steps[it]) }
            }
        }
        item {
            // Car odometer: the user types the real reading once; GPS distance keeps adding to it.
            var editing by remember { mutableStateOf(false) }
            var text by remember { mutableStateOf("") }
            Row2(t.carOdo) {
                if (!editing) Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Ltr { T("${v.odo} ${t.km}", 22.sp, weight = FontWeight.Bold) }
                    Btn(t.edit) { text = v.s.odoKm.toLong().toString(); editing = true }
                } else Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Ltr {
                        BasicTextField(text, { n -> text = n.filter { it.isDigit() }.take(7) }, singleLine = true,
                            textStyle = TextStyle(color = p.txt, fontSize = 24.sp, fontWeight = FontWeight.Bold), cursorBrush = SolidColor(p.acc),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.width(170.dp).clip(RoundedCornerShape(12.dp)).background(p.card).border(2.dp, p.acc, RoundedCornerShape(12.dp)).padding(horizontal = 14.dp, vertical = 8.dp))
                    }
                    Btn(t.save) { text.toLongOrNull()?.let { com.carlauncher.core.Core.engine.setOdo(it.toDouble()) }; editing = false }
                    Btn(t.cancel) { editing = false }
                }
            }
        }
        item {
            Row2(t.autoRec) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (ctl.bgAllowed && ctl.battAllowed) T(t.autoRecOn, 16.sp, p.acc, weight = FontWeight.Bold)
                    else Btn(if (ctl.bgAllowed) t.autoRecLast else t.autoRecAllow) { ctl.system("autorec") }
                }
            }
        }
        item { Row2(t.maint) { Btn(if (v.maintDue.isNotEmpty()) "${t.maintDueT}: ${v.maintDue.size}" else if (v.oilLeft != null) "${t.oil} · ${t.oilLeftTxt(v.oilLeft)}" else t.edit) { ctl.sheet = Sheet.OIL } } }
        item { Row2(t.margin) { Stepper("+${pr.margin}", { pr.setMarginKmh(pr.margin - 5) }, { pr.setMarginKmh(pr.margin + 5) }) } }
        item { Row2(t.fallback) { Stepper("${pr.fallbackLimit}", { pr.setFallbackKmh(pr.fallbackLimit - 10) }, { pr.setFallbackKmh(pr.fallbackLimit + 10) }) } }
        item { Row2(t.cams) { Sw(pr.cameraAlerts) { pr.setCameraAlertsOn(it) } } }
        item {
            Row2(t.sound) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Btn(t.test) { ctl.system("sound") }
                    Drop(t.sounds[pr.soundStyle.coerceIn(0, 4)], t.sounds) { pr.setSoundStyleIdx(it); ctl.system("sound") }
                }
            }
        }
        item {
            Row2(t.overlay) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (pr.overlayOn && !ctl.overlayAllowed) Btn(t.allowOverlay) { ctl.system("overlay") }
                    Sw(pr.overlayOn) { pr.setOverlayOnV(it); if (it && !ctl.overlayAllowed) ctl.system("overlay") }
                }
            }
        }
        if (pr.overlayOn) item { Row2(t.overlayAlways) { Sw(pr.overlayAlways) { pr.setOverlayAlwaysV(it) } } }
        item { Row2(t.camSound) { Sw(pr.camSound) { pr.setCamSoundOn(it) } } }
        item { Row2(t.overSound) { Sw(pr.overSound) { pr.setOverSoundOn(it) } } }
        item { Row2(t.simMode) { Sw(pr.simulate) { pr.setSimulateOn(it) } } }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) { Btn(t.defLauncher) { ctl.system("home") }; Btn(t.stockLauncher) { ctl.system("stock") } }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) { Btn(t.sysBright) { ctl.system("write") }; Btn(t.notifAccess) { ctl.system("notif") }; Btn(t.diag) { ctl.system("diag") } }
            }
        }
        item {
            val ctx = androidx.compose.ui.platform.LocalContext.current
            val U = com.carlauncher.core.Updater
            val st = U.state
            Row2("${t.updates} · ${t.version} ${remember { U.installedName(ctx) }}") {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    T(t.updState(st.name, U.newName, (U.progress * 100).toInt()), 14.sp, if (st == com.carlauncher.core.Updater.St.AVAILABLE) p.acc else p.mut)
                    if (st == com.carlauncher.core.Updater.St.AVAILABLE || st == com.carlauncher.core.Updater.St.NEED_PERMISSION || st == com.carlauncher.core.Updater.St.FAILED && U.newName.isNotEmpty()) Btn(t.installUpd) { ctl.system("update") }
                    else if (st != com.carlauncher.core.Updater.St.CHECKING && st != com.carlauncher.core.Updater.St.DOWNLOADING && st != com.carlauncher.core.Updater.St.INSTALLING) Btn(t.checkUpd) { ctl.system("check") }
                }
            }
        }
        item { T("${t.longPress} (${t.maps} / ${t.carplay}) · ${t.osm}", 13.sp, p.mut) }
    }
}

@Composable
private fun MusicBody(ctl: Ctl) {
    val p = LocalPal.current; val t = LocalStr.current; val np = ctl.nowPlaying
    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Box(Modifier.size(150.dp).clip(RoundedCornerShape(32.dp)).background(p.card2), contentAlignment = Alignment.Center) { Icon(Ico.MUSIC, p.acc, 70.dp) }
        Spacer(Modifier.height(18.dp)); T(np.title ?: t.nothing, 26.sp, weight = FontWeight.Bold); T(np.artist ?: "", 16.sp, p.mut)
        Spacer(Modifier.height(24.dp)); MediaButtons(ctl, 72.dp)
        if (!ctl.notifAllowed) { Spacer(Modifier.height(24.dp)); Btn(t.notifAccess) { ctl.system("notif") } }
    }
}

@Composable
private fun AccelBody(ctl: Ctl, v: View) {
    val p = LocalPal.current; val t = LocalStr.current; val s = v.s
    val running = s.run0100 != null
    val big = when { running -> v.run0100; s.last0100 != null -> v.last0100; else -> "0.0" }
    val pr = v.p; val rolling = pr.accFrom > 0
    val status = when { running -> t.timing; s.armed0100 -> if (rolling) t.readyRolling(pr.accFrom) else t.ready; else -> if (rolling) t.autoRolling(pr.accFrom) else t.auto0100 }
    Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1.3f), horizontalAlignment = Alignment.CenterHorizontally) {
            Ltr { Row(verticalAlignment = Alignment.Bottom) { T(big, 150.sp, if (running) p.acc else p.txt, Fonts.rally, lh = 150.sp); T(" s", 36.sp, p.mut, Fonts.rally) } }
            Spacer(Modifier.height(8.dp))
            T(status, 18.sp, if (s.armed0100 || running) p.acc else p.mut, weight = FontWeight.Medium)
            Spacer(Modifier.height(18.dp))
            Ltr {
                Box(Modifier.fillMaxWidth(0.85f).height(14.dp).clip(RoundedCornerShape(7.dp)).background(p.card2)) {
                    Box(Modifier.fillMaxWidth(((s.speed - pr.accFrom) / (pr.accTo - pr.accFrom).toFloat()).coerceIn(0f, 1f)).fillMaxHeight().background(p.acc))
                }
            }
            Spacer(Modifier.height(6.dp)); Ltr { T("${v.speed} / ${pr.accTo} ${t.kmh}", 16.sp, p.mut) }
        }
        Column(Modifier.weight(1f).padding(start = 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            // speed range: quick presets + from/to steppers
            T(t.accRange, 15.sp, p.mut)
            Ltr {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(0 to 60, 0 to 100, 0 to 120, 0 to 200, 60 to 120, 80 to 120, 100 to 200).forEach { (f, to) ->
                        val on = pr.accFrom == f && pr.accTo == to
                        Box(Modifier.weight(1f).height(44.dp).clip(RoundedCornerShape(12.dp)).background(if (on) p.acc else p.card2).tap { pr.setAccRange(f, to) }, contentAlignment = Alignment.Center) {
                            T("$f–$to", 13.sp, if (on) p.onAcc else p.txt, weight = FontWeight.Bold)
                        }
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                T(t.from, 15.sp, p.mut); Stepper("${pr.accFrom}", { pr.setAccRange(pr.accFrom - 10, pr.accTo) }, { pr.setAccRange(pr.accFrom + 10, maxOf(pr.accTo, pr.accFrom + 20)) })
                Spacer(Modifier.weight(1f))
                T(t.to, 15.sp, p.mut); Stepper("${pr.accTo}", { pr.setAccRange(pr.accFrom, pr.accTo - 10) }, { pr.setAccRange(pr.accFrom, pr.accTo + 10) })
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Column(Modifier.weight(1f).clip(RoundedCornerShape(18.dp)).background(p.card2).padding(18.dp)) { T(t.last, 15.sp, p.mut); Ltr { T(v.last0100 + " s", 34.sp, font = Fonts.rally) } }
                Column(Modifier.weight(1f).clip(RoundedCornerShape(18.dp)).background(p.card2).padding(18.dp)) { T(t.best, 15.sp, p.mut); Ltr { T(v.best0100 + " s", 34.sp, p.acc, Fonts.rally) } }
            }
            Box(Modifier.fillMaxWidth().height(64.dp).clip(RoundedCornerShape(18.dp)).background(p.acc).tap { ctl.arm0100() }, contentAlignment = Alignment.Center) {
                T(t.newRun, 22.sp, p.onAcc, weight = FontWeight.Bold)
            }
            Box(Modifier.fillMaxWidth().height(50.dp).clip(RoundedCornerShape(18.dp)).border(1.dp, p.line, RoundedCornerShape(18.dp)).tap { ctl.reset0100() }, contentAlignment = Alignment.Center) {
                T(t.reset, 18.sp)
            }
            T(t.safety, 13.sp, p.mut)
        }
    }
}
