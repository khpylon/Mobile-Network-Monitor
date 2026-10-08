package org.khpylon.mobnetmonitor

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import org.khpylon.mobnetmonitor.ui.theme.MobNetMonitorTheme
import android.app.Activity
import android.media.RingtoneManager
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.scrollable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.Icon
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToDown
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.TextUnitType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp


object Constants {
    const val LOGTAG = "GSV/VLGI"  // "Use of Weapons"

}

class MainActivity : ComponentActivity() {
    @OptIn(ExperimentalMaterial3Api::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val context = applicationContext

//        val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
//            putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
//        }
//        startActivity(intent)

        // Check for a prior application crash, and dump a log file if so
        checkLogcat(context)?.let { crashMessage ->
            Toast.makeText(context, crashMessage, Toast.LENGTH_SHORT).show()
        }

        val storage = Storage(applicationContext)
        if (!TelephonyService.isRunning) {
            Log.d(Constants.LOGTAG, "MainActivity.onCreate(): starting Telephony service")
            val startIntent = Intent(applicationContext, TelephonyService::class.java)
            ContextCompat.startForegroundService(applicationContext, startIntent)
        }

        if (applicationContext.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
            && storage.notificationPermission == StorageConstants.PERMISSION_GRANTED
        ) {
            storage.notificationPermission = StorageConstants.PERMISSION_DENIED
        } else if (applicationContext.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
            && storage.notificationPermission != StorageConstants.PERMISSION_GRANTED
        ) {
            storage.notificationPermission = StorageConstants.PERMISSION_GRANTED
        }

        setContent {
            MobNetMonitorTheme {

                var displayInstructions by remember { mutableStateOf(false) }
                var displayWhatsNew by remember { mutableStateOf(storage.newInstall) }
                var displayAppInfo by remember { mutableStateOf(false) }

                Scaffold(
                    topBar = {
                        TopAppBar(
                            title = { Text(applicationContext.getString(R.string.app_name)) },
                            actions = {
                                val releaseNotes = context.getString(R.string.release_notes_menu)
                                val appUsage = context.getString(R.string.app_usage_menu)
                                val about = context.getString(R.string.about_menu)
                                AppMenu(
                                    listOf(releaseNotes, appUsage, about)
                                ) { value ->
                                    when (value) {
                                        releaseNotes -> displayWhatsNew = true
                                        appUsage -> displayInstructions = true
                                        about -> displayAppInfo = true
                                    }
                                }
                            }
                        )
                    },
                    modifier = Modifier.fillMaxSize()
                )
                { innerPadding ->

                    // Display a dialog explaining changes (this is done automatically when a new
                    // version of the app is loaded).
                    if (displayWhatsNew) {
                        DisplayChangelog(
                            context = context,
                            onDismissRequest = { displayWhatsNew = false }
                        )
                    }

                    // Display information about the app itself
                    if (displayAppInfo) {
                        InfoDialog(
                            onDismissRequest = { displayAppInfo = false },
                            dialogTitle = stringResource(R.string.about_the_app_title),
                            dialogText =
                                buildAnnotatedString {
                                    append(context.getString(R.string.app_version))
                                    append(": ")
                                    append(BuildConfig.VERSION_NAME)
                                    append("\n\n")
                                    append(stringResource(R.string.about_more_info))
                                }
                        )
                    }

                    // Display instructions for using the app
                    if (displayInstructions) {
                        InfoDialog(
                            onDismissRequest = { displayInstructions = false },
                            dialogTitle = stringResource(R.string.using_the_app_title),
                            dialogText =
                                buildAnnotatedString {

                                    // How to use the widget
                                    append(stringResource(R.string.using_the_app_instructions))

                                    // How to find out more about the app
                                    append("\n\n")
                                    withStyle(
                                        style = SpanStyle(
                                            fontSize = TextUnit(16f, TextUnitType.Sp),
                                            fontWeight = FontWeight.Bold
                                        )
                                    ) {
                                        append(stringResource(R.string.more_info_title))
                                    }
                                    append("\n\n")
                                    append(stringResource(R.string.more_info_description))
                                }
                        )
                    }

                    MainLayout(
                        modifier = Modifier.padding(innerPadding)
                    )
                }
            }
        }
    }
}

@Composable
fun InfoDialog(
    onDismissRequest: () -> Unit,
    onConfirmRequest: () -> Unit = {},
    dialogTitle: String,
    dialogText: AnnotatedString,
    confirmText: String? = null,
    dismissText: String? = null,
) {
    AlertDialog(
        icon = {
            Icon(painter = painterResource(R.drawable.info_24px), contentDescription = "")
        },
        title = {
            Text(text = dialogTitle)
        },
        text = {
            Text(
                text = dialogText,
                modifier = Modifier.verticalScroll(rememberScrollState())
            )
        },
        onDismissRequest = { onDismissRequest() },

        // Only use confirm and dismiss if a button text exists
        confirmButton = {
            if (confirmText != null) {
                TextButton(
                    onClick = {
                        onConfirmRequest()
                    }
                ) {
                    Text(confirmText)
                }
            }
        },
        dismissButton = {
            if (dismissText != null) {
                TextButton(
                    onClick = {
                        onDismissRequest()
                    }
                ) {
                    Text(dismissText)
                }
            }
        }
    )
}

fun Modifier.enabledState(enabled: Boolean): Modifier = if (enabled) {
        this
    } else {
        this
        // Lower opacity to mimic a grayed-out appearance
        .graphicsLayer { alpha = 0.5f }
        // Intercepts pointer inputs so clicks don't bleed through
        .pointerInput(Unit) {
            awaitPointerEventScope {
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    // Check if a click/tap down occurred
                    if (event.changes.any { it.changedToDown() }) {
                        // Consume the event so any contained composables can't see it
                        event.changes.forEach { it.consume() }
                    }
                }
            }
        }
}

@Composable
fun MainLayout(modifier: Modifier = Modifier) {

    val context = LocalContext.current // .applicationContext
    val storage = Storage(context)

    var notificationPermission by remember { mutableStateOf(storage.notificationPermission) }

    var selectedRingtoneUri by remember { mutableStateOf<Uri?>(storage.ringTone) }

    val ringtone = RingtoneManager.getRingtone(context, selectedRingtoneUri)
    var selectedRingtoneTitle by remember { mutableStateOf(ringtone.getTitle(context)) }

    if( notificationPermission != StorageConstants.PERMISSION_GRANTED
        && storage.alertMode and StorageConstants.MODE_NOTIFICATION == StorageConstants.MODE_NOTIFICATION)
    {
        storage.alertMode = storage.alertMode xor StorageConstants.MODE_NOTIFICATION
    }

    var alertMode by remember { mutableStateOf(storage.alertMode) }

    var applyRingtone by remember { mutableStateOf(storage.applyRingtone) }

    val ringtoneLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            result.data?.let { intent ->
                // Retrieve the selected ringtone URI
                val uri =
                    intent.getParcelableExtra(
                        RingtoneManager.EXTRA_RINGTONE_PICKED_URI,
                        Uri::class.java
                    )
                selectedRingtoneUri = uri
                storage.ringTone = uri!!
                val ringtone = RingtoneManager.getRingtone(context, uri)
                // Extract the user-friendly title
                selectedRingtoneTitle = ringtone?.getTitle(context) ?: "Unknown Ringtone"
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {

        Text(
            text = buildAnnotatedString {
                append("This app monitors the status of your cellular network connection. ")
                append("Should you lose network service for a period of time, it will sound ")
                append("an alert when service is re-established.")
            },
            modifier = modifier
        )

        HorizontalDivider(
            modifier = Modifier.padding(vertical = 8.dp),
            thickness = 3.dp,
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center
        )
        {
            Text(
                text = stringResource(R.string.tooltip_help),
                fontSize = 12.sp,
                modifier = Modifier.padding(5.dp)
            )
        }

        NotificationPermission(context, onPermissionChange = { value ->
            notificationPermission = value
            if( notificationPermission != StorageConstants.PERMISSION_GRANTED
                && alertMode and StorageConstants.MODE_NOTIFICATION == StorageConstants.MODE_NOTIFICATION)
            {
                alertMode = alertMode xor StorageConstants.MODE_NOTIFICATION
                storage.alertMode = alertMode
            }
        })

        HorizontalDivider(
            modifier = Modifier.padding(vertical = 8.dp),
            thickness = 3.dp,
        )

        Box(
            modifier = Modifier
                .clickable(
                    notificationPermission == StorageConstants.PERMISSION_GRANTED, "label",
                    onClick = {
                        alertMode =
                            if (notificationPermission == StorageConstants.PERMISSION_GRANTED) {
                                when (alertMode) {
                                    StorageConstants.MODE_DISABLED -> StorageConstants.MODE_SOUND
                                    StorageConstants.MODE_SOUND -> StorageConstants.MODE_NOTIFICATION
                                    StorageConstants.MODE_NOTIFICATION -> StorageConstants.MODE_BOTH
                                    else -> StorageConstants.MODE_DISABLED
                                }
                            } else {
                                when (alertMode) {
                                    StorageConstants.MODE_DISABLED -> StorageConstants.MODE_SOUND
                                    else -> StorageConstants.MODE_DISABLED
                                }
                            }

                        storage.alertMode = alertMode
                    }
                )
//                .enabledState( notificationPermission == StorageConstants.PERMISSION_GRANTED)

        ) {
            Text(
                text = buildAnnotatedString {
                    withStyle(style = SpanStyle(fontWeight = FontWeight.Normal)) {
                        append("Alert options (tap to change)")
                    }
                    append("\n  ")
                    withStyle(style = SpanStyle(fontStyle = FontStyle.Italic)) {
                        append(
                            when (alertMode) {
                                StorageConstants.MODE_DISABLED -> "Disabled"
                                StorageConstants.MODE_SOUND -> "Sound only"
                                StorageConstants.MODE_NOTIFICATION -> "Notification only"
                                else -> "Notification and sound"
                            }
                        )
                    }
                }
            )
        }

        // If the alert mode uses sound, show sound controls
        HorizontalDivider(
            modifier = Modifier.padding(vertical = 8.dp),
            thickness = 3.dp,
        )

        Box(
            modifier = Modifier
                .enabledState(notificationPermission == StorageConstants.PERMISSION_DENIED
                        || alertMode == StorageConstants.MODE_SOUND
                        || alertMode == StorageConstants.MODE_BOTH)
                .clickable(
                    true, "label",
                    onClick = {
                        val intent = Intent(RingtoneManager.ACTION_RINGTONE_PICKER).apply {
                            putExtra(
                                RingtoneManager.EXTRA_RINGTONE_TYPE,
                                RingtoneManager.TYPE_RINGTONE
                            )
                            putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true)
                            putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, true)
                            putExtra(
                                RingtoneManager.EXTRA_RINGTONE_EXISTING_URI,
                                selectedRingtoneUri
                            )
                        }
                        ringtoneLauncher.launch(intent)
                    }
                )
        ) {
            Text(
                text = buildAnnotatedString {
                    withStyle(style = SpanStyle(fontWeight = FontWeight.Normal)) {
                        append("Alert ringtone (tap to select)")
                    }
                    append("\n  ")
                    withStyle(style = SpanStyle(fontStyle = FontStyle.Italic)) {
                        append(selectedRingtoneTitle)
                    }
                }
            )
        }

        // Only ask about using selected ringtone for notification too when notifications
        // are enabled and the alert mode is notifications with sound
        val showOk = alertMode == StorageConstants.MODE_BOTH && notificationPermission == StorageConstants.PERMISSION_GRANTED
        Box(
            modifier = Modifier
                .enabledState(showOk)
        )
        {
            OptionSwitchRow(
                tooltip = "",
                desc = buildAnnotatedString {
                    withStyle(style = SpanStyle(fontWeight = FontWeight.Normal)) {
                        append("Apply alert ringtone to notifications")
                    }
                    append("\n  Status: ")
                    withStyle(style = SpanStyle(fontStyle = FontStyle.Italic)) {
                        append(
                            when (applyRingtone) {
                                false -> "Disabled"
                                true -> "Enabled"
                            }
                        )
                    }
                },
                isChecked = applyRingtone,
                onClick = { value ->
                    if(showOk) {
                        applyRingtone = value
                        storage.applyRingtone = value
                        if (!value) {
                            // TODO: undo changes to notification channel
                        }
                    }
                }
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
fun MainLayoutPreview() {
    MobNetMonitorTheme {
        MainLayout()
    }
}

