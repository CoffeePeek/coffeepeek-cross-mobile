package com.coffeepeek.feature.loyalty.impl.ui

import com.coffeepeek.feature.loyalty.impl.resources.*
import org.jetbrains.compose.resources.stringResource
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.coffeepeek.core.designsystem.component.CoffeePeekButton
import com.coffeepeek.core.designsystem.theme.CoffeePeekTheme
import com.coffeepeek.feature.loyalty.api.LoyaltyEnrollment
import com.coffeepeek.feature.loyalty.api.LoyaltyEntry
import com.coffeepeek.feature.loyalty.api.ShopProgram
import java.util.UUID
import kotlinx.coroutines.launch
import org.jetbrains.compose.ui.tooling.preview.Preview

@Composable
fun ShopLoyaltyEntry(slug: String, programs: LoyaltyEntry, customer: LoyaltyEnrollment?, login: () -> Unit) {
    key(slug, customer) {
        val program by produceState<ShopProgram?>(null, programs) {
            value = programs.programByShop(slug).getOrNull()?.takeIf { !it.paused && it.stampThreshold != null }
        }
        val visible = program
        if (visible != null) {
            val attempt = remember(visible.id) { UUID.randomUUID().toString() }
            var state by remember(visible.id) { mutableStateOf(JoinState.Ready) }
            val scope = rememberCoroutineScope()
            ProgramCard(visible, state, customer != null) {
                if (customer == null) login()
                else if (state == JoinState.Ready || state == JoinState.Error) {
                    state = JoinState.Joining
                    scope.launch {
                        state = if (customer.join(programs, slug, visible.id, attempt).isSuccess) JoinState.Joined
                        else JoinState.Error
                    }
                }
            }
        }
    }
}

private enum class JoinState { Ready, Joining, Joined, Error }

@Composable
private fun ProgramCard(program: ShopProgram, state: JoinState, signedIn: Boolean, click: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(program.name, style = MaterialTheme.typography.titleMedium)
        Text(stringResource(Res.string.loyalty_threshold, program.stampThreshold.toString()))
        if (state == JoinState.Joined) Text(stringResource(Res.string.loyalty_joined))
        else {
            if (state == JoinState.Error) Text(stringResource(Res.string.loyalty_join_error))
            val title = if (signedIn) stringResource(Res.string.loyalty_join) else stringResource(Res.string.loyalty_login)
            CoffeePeekButton(title, click, enabled = state != JoinState.Joining)
        }
    }
}

@Preview @Composable private fun ProgramLight() = CoffeePeekTheme(darkTheme = false) {
    ProgramCard(ShopProgram("test", "Кофе в подарок", false, 6), JoinState.Ready, true) {}
}

@Preview @Composable private fun ProgramDark() = CoffeePeekTheme(darkTheme = true) {
    ProgramCard(ShopProgram("test", "Кофе в подарок", false, 6), JoinState.Joined, true) {}
}
