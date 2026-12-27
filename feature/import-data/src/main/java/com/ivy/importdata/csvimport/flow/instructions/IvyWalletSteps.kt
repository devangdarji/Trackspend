package com.ivy.importdata.csvimport.flow.instructions

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.ivy.design.l0_system.UI
import com.ivy.design.l0_system.style
import com.ivy.wallet.ui.theme.Gray

@Composable
fun IvyWalletSteps(
    onUploadClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .clip(UI.shapes.r4)
                .background(UI.colors.medium, UI.shapes.r4)
                .border(1.dp, UI.colors.mediumInverse.copy(alpha = 0.08f), UI.shapes.r4)
                .padding(16.dp)
        ) {
            Text(
                text = "Supported Backup Formats",
                style = UI.typo.b2.style(
                    color = UI.colors.pureInverse,
                    fontWeight = FontWeight.ExtraBold
                )
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "• .zip — Standard Trackspend or legacy backup ZIP\n" +
                    "• .tsbak — Password-encrypted Trackspend backup\n" +
                    "• .json — Uncompressed backup JSON",
                style = UI.typo.c.style(
                    color = Gray,
                    fontWeight = FontWeight.Medium
                )
            )
        }

        Spacer(Modifier.height(24.dp))

        UploadFileStep(
            stepNumber = 1,
            text = "Choose your backup file",
            btnTitle = "Select Backup File",
            onUploadClick = onUploadClick
        )
    }
}
