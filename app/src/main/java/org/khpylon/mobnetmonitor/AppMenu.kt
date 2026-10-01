package org.khpylon.mobnetmonitor

import android.content.Context

import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.IconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.painterResource

@Composable
fun AppMenu2(
    context: Context,
    onClick: (String) -> Unit
) {
    var displayMenu by remember { mutableStateOf(false) }

    // Creating Icon button for dropdown menu
    IconButton(onClick = { displayMenu = !displayMenu }) {
        Icon(
            painter = painterResource(R.drawable.more_vert),
 "")
    }

    // Create a dropdown menu
    DropdownMenu(
        expanded = displayMenu,
        onDismissRequest = { displayMenu = false },
    ) {
        val releaseNotes = context.getString(R.string.release_notes_menu)
        val appUsage = context.getString(R.string.app_usage_menu)
        val about = context.getString(R.string.about_menu)

        // Add in each menu item
        DropdownMenuItem(
            onClick = {
                displayMenu = false
                onClick(releaseNotes)
            },
            text = { Text(text = releaseNotes) }
        )
        DropdownMenuItem(
            onClick = {
                displayMenu = false
                onClick(appUsage)
            },
            text = { Text(text = appUsage) }
        )
        DropdownMenuItem(
            onClick = {
                displayMenu = false
                onClick(about)
            },
            text = { Text(about) }
        )
    }
}

@Composable
fun AppMenu(
    options: List<String>,
    onClick: (String) -> Unit
) {
    var displayMenu by remember { mutableStateOf(false) }

    // Creating Icon button for dropdown menu
    IconButton(onClick = { displayMenu = !displayMenu }) {
        Icon(
            painter = painterResource(R.drawable.more_vert),
            "")
    }

    // Create a dropdown menu
    DropdownMenu(
        expanded = displayMenu,
        onDismissRequest = { displayMenu = false },
    ) {

        for( option in options )
        {
        // Add in each menu item
            DropdownMenuItem(
                onClick = {
                    displayMenu = false
                    onClick(option)
                },
                text = { Text(text = option) }
            )
        }
    }
}

