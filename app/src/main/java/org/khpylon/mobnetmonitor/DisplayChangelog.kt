package org.khpylon.mobnetmonitor

import android.util.Log
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import android.content.Context
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.TextUnitType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.mikepenz.markdown.m3.Markdown
import java.io.BufferedReader
import java.io.InputStreamReader
import java.util.stream.Collectors

@Composable
fun DisplayChangelog (
    context: Context,
    onDismissRequest: () -> Unit,
)
{
    // Do we need to show the full changelog?
    var viewFullNotes by remember { mutableStateOf(false) }

    // If this is the first time loading the app, update the app version info
    val storage = Storage(context)
    if (storage.newInstall) {
        storage.updateAppVersion()
    }
    storage.newInstall = false

    // Read the change log
    val assetManager = context.assets
    val fullRelease =
        try {
            val inStream = assetManager.open("CHANGELOG.md")
            val reader = BufferedReader(InputStreamReader(inStream))
            reader.lines().collect(Collectors.joining("\n"))
        } catch (_: Exception) {
            ""
        }

    // Locate just the first entry
    val lastAppVersion = storage.lastAppVersion
    Log.d(Constants.LOGTAG, "lastAppVersion is $lastAppVersion")
    val latestRelease =
        try {
            context.getString(R.string.recent_changes) +
                    fullRelease.substring(
                        0,
                        fullRelease.indexOf("**$lastAppVersion")-4
                    )
        } catch (_ : StringIndexOutOfBoundsException) {
            fullRelease
        }

    Dialog(
        onDismissRequest = onDismissRequest
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .fillMaxHeight(0.65f)
                .verticalScroll(rememberScrollState())
        )
        {
            Column {

                // Display header
                Text(text = buildAnnotatedString {
                        withStyle(
                            style = SpanStyle(
                                fontSize = TextUnit(18f, TextUnitType.Sp),
                                fontWeight = FontWeight.Bold
                            )
                        ) {
                            append(context.getString(R.string.release_notes_menu))
                        }
                    },
                    modifier = Modifier
                        .padding(10.dp)
                        .align(Alignment.CenterHorizontally)
                    )

                // Display release notes
                Markdown(
                    content = if (viewFullNotes) fullRelease else latestRelease,
                    modifier = Modifier
                        .padding(10.dp)
                )

                // If not full notes, display button giving that option
                if (!viewFullNotes) {
                    val buttonColors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.background
                    )
                    Button(
                        onClick = {
                            viewFullNotes = true
                        },
                        colors = buttonColors,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .align(alignment = Alignment.CenterHorizontally)
                    ) {
                        Text(stringResource(R.string.view_prior_release_notes_button))
                    }
                }
            }
        }
    }
}



