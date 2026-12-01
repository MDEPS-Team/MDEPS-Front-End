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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Surface
import androidx.compose.material3.TextButton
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
            TermsArticles(Modifier.fillMaxSize().padding(padding), PaddingValues(20.dp))
        }
    }
}

/** Modal del registro: muestra los artículos y obliga a aceptar o rechazar. */
@Composable
fun TermsAcceptanceDialog(onAccept: () -> Unit, onReject: () -> Unit) {
    Dialog(
        onDismissRequest = onReject,
        properties = DialogProperties(dismissOnClickOutside = false),
    ) {
        Surface(shape = RoundedCornerShape(24.dp), color = Vx.Surface) {
            Column(Modifier.fillMaxWidth().fillMaxHeight(0.85f).padding(20.dp)) {
                Text(stringResource(R.string.terms_title), color = Vx.Ink, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Text(
                    stringResource(R.string.terms_accept_hint),
                    color = Vx.Muted,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(top = 6.dp, bottom = 12.dp),
                )
                HorizontalDivider(color = Vx.Line)
                TermsArticles(Modifier.fillMaxWidth().weight(1f), PaddingValues(vertical = 12.dp))
                HorizontalDivider(color = Vx.Line)
                Button(
                    onClick = onAccept,
                    colors = ButtonDefaults.buttonColors(containerColor = Vx.Ink, contentColor = Vx.Surface),
                    modifier = Modifier.fillMaxWidth().padding(top = 12.dp).heightIn(min = 48.dp),
                ) {
                    Text(stringResource(R.string.terms_accept), fontWeight = FontWeight.SemiBold)
                }
                TextButton(onClick = onReject, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.terms_reject), color = Vx.Muted)
                }
            }
        }
    }
}

@Composable
private fun TermsArticles(modifier: Modifier, contentPadding: PaddingValues) {
    val headings = stringArrayResource(R.array.terms_headings)
    val bodies = stringArrayResource(R.array.terms_bodies)
    LazyColumn(
        modifier = modifier,
        contentPadding = contentPadding,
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
