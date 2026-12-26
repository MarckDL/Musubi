package musubi.app

import android.os.Build
import android.view.WindowManager
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider

/** A card floating over the screen, which is blurred behind it where Android can. Tapping outside closes it. */
@Composable
fun FloatingMenu(
    close: () -> Unit,
    alignment: Alignment = Alignment.Center,
    content: @Composable ColumnScope.() -> Unit,
) = Dialog(close, DialogProperties(usePlatformDefaultWidth = false)) {
    val window = (LocalView.current.parent as DialogWindowProvider).window
    val manager = LocalContext.current.getSystemService(WindowManager::class.java)
    SideEffect {
        // Some phones switch blur off (battery saver, vendor choice): then only dimming separates the menu.
        val blurs = Build.VERSION.SDK_INT >= 31 && manager.isCrossWindowBlurEnabled
        window.setDimAmount(if (blurs) 0.3f else 0.7f)
        if (Build.VERSION.SDK_INT >= 31 && blurs) {
            window.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
            window.attributes = window.attributes.apply { blurBehindRadius = 60 }
        }
    }
    Box(
        Modifier.fillMaxSize().clickable(null, null, onClickLabel = "Cerrar", onClick = close)
            .statusBarsPadding().navigationBarsPadding().padding(start = 16.dp, end = 16.dp, top = 64.dp, bottom = 16.dp),
        contentAlignment = alignment,
    ) {
        Surface(
            // A tap on a blank spot of the card must not reach the layer that closes it.
            Modifier.widthIn(max = 360.dp).fillMaxWidth().pointerInput(Unit) { detectTapGestures {} },
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            shadowElevation = 8.dp,
        ) {
            Column(Modifier.verticalScroll(rememberScrollState()).padding(vertical = 8.dp), content = content)
        }
    }
}

/** A floating card with a title, for longer content than a menu. */
@Composable
fun FloatingPanel(
    title: String,
    close: () -> Unit,
    alignment: Alignment = Alignment.Center,
    content: @Composable ColumnScope.() -> Unit,
) = FloatingMenu(close, alignment) {
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(title, Modifier.fillMaxWidth().semantics { heading() }, style = MaterialTheme.typography.titleLarge)
        content()
    }
}

/** The quick switch between TVs, for the tabs that have no TV cards. */
@Composable
fun TvMenu(tvs: List<SavedTv>, currentId: String?, select: (String) -> Unit, add: () -> Unit, close: () -> Unit) =
    FloatingMenu(close, Alignment.TopCenter) {
        tvs.forEach { tv ->
            val on = tv.id == currentId
            Item(Modifier.selectable(on, role = Role.RadioButton) {
                close()
                if (!on) select(tv.id)
            }) {
                RadioButton(on, onClick = null)
                Text(listOfNotNull(tv.label, tv.brand?.title ?: tv.vendor).distinct().joinToString(" · "))
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Item(Modifier.clickable(role = Role.Button) {
            close()
            add()
        }) {
            Icon(Icons.Rounded.Add, null)
            Text("Agregar televisor")
        }
    }

@Composable
fun Item(action: Modifier, content: @Composable () -> Unit) = Row(
    action.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = 20.dp),
    horizontalArrangement = Arrangement.spacedBy(16.dp),
    verticalAlignment = Alignment.CenterVertically,
) { content() }
