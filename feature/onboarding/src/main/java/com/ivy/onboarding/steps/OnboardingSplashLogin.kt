package com.ivy.onboarding.steps

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraintsScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.ivy.design.l0_system.UI
import com.ivy.design.l0_system.style
import com.ivy.legacy.IvyWalletPreview
import com.ivy.onboarding.OnboardingState
import com.ivy.ui.R
import com.ivy.wallet.ui.theme.Gray
import com.ivy.wallet.ui.theme.Green

@Composable
fun BoxWithConstraintsScope.OnboardingSplashLogin(
    @Suppress("UnusedParameter") onboardingState: OnboardingState,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(UI.colors.pure)
            .systemBarsPadding()
            .navigationBarsPadding(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Image(
            modifier = Modifier.size(width = 112.dp, height = 96.dp),
            painter = painterResource(id = R.drawable.ivy_wallet_logo),
            contentScale = ContentScale.Fit,
            contentDescription = "Trackspend logo"
        )

        Spacer(Modifier.height(28.dp))

        Text(
            text = "Trackspend",
            style = UI.typo.h2.style(
                color = UI.colors.pureInverse,
                fontWeight = FontWeight.ExtraBold
            )
        )

        Spacer(Modifier.height(10.dp))

        Text(
            text = stringResource(R.string.your_personal_money_manager),
            style = UI.typo.b2.style(
                color = Gray,
                fontWeight = FontWeight.SemiBold
            )
        )

        Spacer(Modifier.height(8.dp))

        Text(
            text = "100% Offline • Private",
            style = UI.typo.c.style(
                color = Green,
                fontWeight = FontWeight.Bold
            )
        )
    }
}

@Preview
@Composable
private fun Preview() {
    IvyWalletPreview {
        OnboardingSplashLogin(
            onboardingState = OnboardingState.SPLASH,
        )
    }
}
