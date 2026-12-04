package com.example

import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.GameViewportScreen
import com.example.ui.MainMenuScreen
import com.example.ui.theme.VoxelQuestTheme

class MainActivity : ComponentActivity() {
    private val gameViewModel: GameViewModelHolder by lazy {
        GameViewModelHolder(viewModels<com.example.game.GameViewModel>().value)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val vm = gameViewModel.vm

        setContent {
            VoxelQuestTheme(darkTheme = true) {
                Surface(modifier = Modifier.fillMaxSize()) {
                    val activeSim by vm.activeSimulation.collectAsStateWithLifecycle()
                    val savedWorlds by vm.savedWorlds.collectAsStateWithLifecycle()
                    val settings by vm.settings.collectAsStateWithLifecycle()
                    val aiState by vm.aiState.collectAsStateWithLifecycle()
                    val selectedImageSize by vm.selectedImageSize.collectAsStateWithLifecycle()
                    val mpState by vm.multiplayerState.collectAsStateWithLifecycle()
                    val chatMessages by vm.chatMessages.collectAsStateWithLifecycle()

                    val sim = activeSim
                    if (sim == null) {
                        MainMenuScreen(
                            worlds = savedWorlds,
                            settings = settings,
                            onCreateWorld = vm::createAndLaunchWorld,
                            onLaunchWorld = vm::launchWorld,
                            onCreatePrebuiltMap = vm::createAndLaunchPrebuiltMap,
                            onOpenMapSession = vm::openMapSession,
                            onSaveMapSession = vm::saveMapSession,
                            onDeleteWorld = vm::deleteWorld,
                            onUpdateSettings = vm::updateSettings
                        )
                    } else {
                        GameViewportScreen(
                            sim = sim,
                            settings = settings,
                            aiState = aiState,
                            selectedImageSize = selectedImageSize,
                            multiplayerState = mpState,
                            chatMessages = chatMessages,
                            multiplayerEngine = vm.multiplayerEngine,
                            onAttachRenderer = vm::attachRenderer,
                            onUpdateSettings = vm::updateSettings,
                            onSelectImageSize = vm::selectImageSize,
                            onRunScout = vm::runAiBiomeScout,
                            onRunBlueprint = vm::runAiBlueprint,
                            onRunConceptArt = vm::runAiConceptArt,
                            onSaveNow = vm::saveWorldNow,
                            onSaveAndExit = vm::saveAndExitToMenu
                        )
                    }
                }
            }
        }
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (gameViewModel.vm.onKeyDown(keyCode)) return true
        return super.onKeyDown(keyCode, event)
    }

    override fun onKeyUp(keyCode: Int, event: KeyEvent?): Boolean {
        if (gameViewModel.vm.onKeyUp(keyCode)) return true
        return super.onKeyUp(keyCode, event)
    }

    private class GameViewModelHolder(val vm: com.example.game.GameViewModel)
}
