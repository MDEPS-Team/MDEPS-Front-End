@file:OptIn(ExperimentalMaterial3Api::class)

package com.example.mdeps_application.iam.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.mdeps_application.R
import com.example.mdeps_application.ui.Vx

/** Términos y Condiciones a pantalla completa; se abre desde el registro y desde el perfil. */
@Composable
fun TermsDialog(onDismiss: () -> Unit) {
    val headings = stringArrayResource(R.array.terms_headings)
    val bodies = stringArrayResource(R.array.terms_bodies)
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = Vx.Surface,
            topBar = {
                TopAppBar(
                    title = { Text(stringResource(R.string.terms_title), fontSize = 16.sp, fontWeight = FontWeight.Bold) },
                    navigationIcon = {
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Default.Close, contentDescription = stringResource(R.string.terms_close))
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = Vx.Surface,
                        titleContentColor = Vx.Ink,
                        navigationIconContentColor = Vx.Ink,
                    ),
                )
            },
        ) { padding ->
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                item { Text(stringResource(R.string.terms_updated), color = Vx.Muted, fontSize = 12.sp) }
                items(headings.indices.toList()) { index ->
                    Column(Modifier.fillMaxWidth()) {
                        Text(headings[index], color = Vx.Ink, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                        Text(
                            bodies[index],
                            color = Vx.Ink,
                            fontSize = 14.sp,
                            lineHeight = 20.sp,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                    }
                }
            }
        }
    }
}
