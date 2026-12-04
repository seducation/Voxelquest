package com.example.game

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.AiAdviceResult
import com.example.ai.AiImageResult
import com.example.ai.AiRepository
import com.example.ai.ImageSizeOption
import com.example.ai.PlaceholderAiRepository
import com.example.audio.SoundEngine
import com.example.data.AppDatabase
import com.example.data.GameMode
import com.example.data.GameSettings
import com.example.data.SettingsRepository
import com.example.data.WorldEntity
import com.example.data.WorldRepository
import com.example.multiplayer.ChatMessage
import com.example.multiplayer.MultiplayerEngine
import com.example.multiplayer.MultiplayerState
import com.example.render.VoxelGLRenderer
import com.example.world.BlockType
import com.example.world.DungeonType
import com.example.world.WorldManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

sealed interface AiPanelUiState {
    data object Idle : AiPanelUiState
    data object Loading : AiPanelUiState
    data class AdviceLoaded(val advice: AiAdviceResult) : AiPanelUiState
    data class ImageLoaded(val image: AiImageResult) : AiPanelUiState
    data class Error(val message: String) : AiPanelUiState
}

class GameViewModel(application: Application) : AndroidViewModel(application) {
    private val db = AppDatabase.getInstance(application)
    private val worldRepo = WorldRepository(application, db.worldDao())
    private val settingsRepo = SettingsRepository(application)
    val soundEngine = SoundEngine()
    val multiplayerEngine = MultiplayerEngine()
    private val aiRepository: AiRepository = PlaceholderAiRepository()

    val savedWorlds: StateFlow<List<WorldEntity>> = worldRepo.worlds
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val settings: StateFlow<GameSettings> = settingsRepo.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), GameSettings())

    val multiplayerState: StateFlow<MultiplayerState> = multiplayerEngine.state
    val chatMessages: StateFlow<List<ChatMessage>> = multiplayerEngine.chat

    private val _activeSimulation = MutableStateFlow<GameSimulation?>(null)
    val activeSimulation: StateFlow<GameSimulation?> = _activeSimulation.asStateFlow()

    private val _aiState = MutableStateFlow<AiPanelUiState>(AiPanelUiState.Idle)
    val aiState: StateFlow<AiPanelUiState> = _aiState.asStateFlow()

    private val _selectedImageSize = MutableStateFlow(ImageSizeOption.SIZE_1K)
    val selectedImageSize: StateFlow<ImageSizeOption> = _selectedImageSize.asStateFlow()

    private var simLoopJob: Job? = null
    private var rendererRef: VoxelGLRenderer? = null
    private val saveMutex = Mutex()

    init {
        viewModelScope.launch {
            settings.collect { s ->
                soundEngine.sfxEnabled = s.sfxEnabled
                soundEngine.musicEnabled = s.musicEnabled
            }
        }
        viewModelScope.launch {
            multiplayerEngine.incomingBlockDeltas.collect { delta ->
                _activeSimulation.value?.worldManager?.setBlock(
                    delta.wx, delta.y, delta.wz, BlockType.fromId(delta.blockId), markModified = true
                )
            }
        }
    }

    fun attachRenderer(renderer: VoxelGLRenderer) {
        rendererRef = renderer
    }

    fun createAndLaunchWorld(name: String, seedText: String, mode: GameMode) {
        viewModelScope.launch {
            val seed = seedText.toLongOrNull() ?: seedText.hashCode().toLong().let {
                if (seedText.isBlank()) System.currentTimeMillis() else it
            }
            val entity = worldRepo.createNewWorld(name, seed, mode)
            launchWorld(entity)
        }
    }

    fun launchWorld(entity: WorldEntity) {
        simLoopJob?.cancel()
        rendererRef?.clearMeshCache()

        val worldMgr = WorldManager(
            worldId = entity.worldId,
            seed = entity.seed,
            chunkDir = worldRepo.getChunkDirectory(entity.worldId),
            renderRadius = settings.value.renderDistance
        )
        val sim = GameSimulation(
            worldId = entity.worldId,
            worldName = entity.name,
            worldManager = worldMgr,
            soundEngine = soundEngine,
            initialMode = runCatching { GameMode.valueOf(entity.gameMode) }.getOrDefault(GameMode.SURVIVAL),
            initialX = entity.playerX,
            initialY = entity.playerY,
            initialZ = entity.playerZ,
            initialYaw = entity.yawDeg,
            initialPitch = entity.pitchDeg,
            initialHealth = entity.health,
            initialHunger = entity.hunger,
            initialTime = entity.timeOfDay,
            initialInventory = worldRepo.decodeSlots(entity.inventoryJson, 36),
            initialChest = worldRepo.decodeSlots(entity.chestJson, 18),
            initialDefeatedBosses = entity.defeatedBossesCsv.split(",").filter { it.isNotBlank() }.toSet()
        )
        sim.remotePlayersProvider = { multiplayerEngine.remotePlayers.toList() }
        sim.onBlockChanged = { wx, y, wz, bid ->
            multiplayerEngine.broadcastBlockDelta(wx, y, wz, bid)
        }
        _activeSimulation.value = sim
        soundEngine.startMusic()

        simLoopJob = viewModelScope.launch(Dispatchers.Default) {
            var lastNs = System.nanoTime()
            var saveAccum = 0f
            var netAccum = 0f
            while (isActive) {
                val now = System.nanoTime()
                val dt = (now - lastNs) / 1_000_000_000f
                lastNs = now

                sim.step(dt, settings.value)

                netAccum += dt
                if (netAccum >= 0.12f) {
                    netAccum = 0f
                    if (multiplayerState.value.isConnected) {
                        val hudNow = sim.hudState.value
                        val held = hudNow.hotbar.getOrNull(hudNow.selectedSlot)?.item?.displayName ?: "Hand"
                        multiplayerEngine.broadcastPlayerMove(
                            x = sim.px,
                            y = sim.py,
                            z = sim.pz,
                            yaw = sim.yawDeg,
                            heldItem = held,
                            stance = sim.stance,
                            isClimbing = sim.isClimbing,
                            isSwimming = sim.inWater,
                            isFlying = sim.isFlying,
                            isSprinting = sim.isSprinting,
                            isAirborne = !sim.onGround && !sim.isClimbing && !sim.inWater && !sim.isFlying,
                            vy = sim.vy
                        )
                    }
                }

                saveAccum += dt
                if (saveAccum >= 10f) {
                    saveAccum = 0f
                    persistCurrentWorld(sim)
                }
                delay(20L) // ~50Hz simulation tick
            }
        }
    }

    fun saveAndExitToMenu() {
        val sim = _activeSimulation.value
        _activeSimulation.value = null
        simLoopJob?.cancel()
        simLoopJob = null
        soundEngine.stopMusic()
        multiplayerEngine.disconnect()
        if (sim != null) {
            sim.setModal(ActiveModal.NONE)
            viewModelScope.launch(NonCancellable + Dispatchers.IO) {
                persistCurrentWorld(sim)
            }
        }
    }

    fun saveWorldNow() {
        val sim = _activeSimulation.value ?: return
        viewModelScope.launch(Dispatchers.IO) { persistCurrentWorld(sim) }
    }

    private suspend fun persistCurrentWorld(sim: GameSimulation) {
        saveMutex.withLock {
            try {
                val hud = sim.hudState.value
                withContext(Dispatchers.IO) {
                    sim.worldManager.saveAllModifiedChunks()
                }
                worldRepo.saveWorld(
                    WorldEntity(
                        worldId = sim.worldId,
                        name = hud.worldName,
                        seed = sim.worldManager.seed,
                        gameMode = hud.gameMode.name,
                        playerX = sim.px,
                        playerY = sim.py,
                        playerZ = sim.pz,
                        yawDeg = sim.yawDeg,
                        pitchDeg = sim.pitchDeg,
                        health = hud.health,
                        hunger = hud.hunger,
                        timeOfDay = hud.timeOfDay,
                        defeatedBossesCsv = hud.defeatedBossIds.joinToString(","),
                        inventoryJson = worldRepo.encodeSlots(hud.inventory, 36),
                        chestJson = worldRepo.encodeSlots(hud.chestSlots, 18),
                        lastPlayedMs = System.currentTimeMillis()
                    )
                )
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
            }
        }
    }

    fun deleteWorld(worldId: String) {
        viewModelScope.launch { worldRepo.deleteWorld(worldId) }
    }

    fun updateSettings(transform: (GameSettings) -> GameSettings) {
        viewModelScope.launch { settingsRepo.updateSettings(transform) }
    }

    fun selectImageSize(size: ImageSizeOption) {
        _selectedImageSize.value = size
    }

    fun runAiBiomeScout() {
        val sim = _activeSimulation.value ?: return
        val hud = sim.hudState.value
        viewModelScope.launch {
            _aiState.value = AiPanelUiState.Loading
            try {
                val res = aiRepository.analyzeWorldAndAdvise(
                    worldName = hud.worldName,
                    biome = hud.currentBiome,
                    nearbyDungeon = hud.currentDungeon,
                    health = hud.health,
                    defeatedBossCount = hud.defeatedBossIds.size
                )
                _aiState.value = AiPanelUiState.AdviceLoaded(res)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _aiState.value = AiPanelUiState.Error(e.localizedMessage ?: "AI analysis failed.")
            }
        }
    }

    fun runAiBlueprint(themePrompt: String) {
        val sim = _activeSimulation.value ?: return
        val hud = sim.hudState.value
        viewModelScope.launch {
            _aiState.value = AiPanelUiState.Loading
            try {
                val res = aiRepository.generateBlueprintSuggestion(themePrompt, hud.currentBiome)
                _aiState.value = AiPanelUiState.AdviceLoaded(res)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _aiState.value = AiPanelUiState.Error(e.localizedMessage ?: "Blueprint generation failed.")
            }
        }
    }

    fun runAiConceptArt(prompt: String) {
        viewModelScope.launch {
            _aiState.value = AiPanelUiState.Loading
            try {
                val res = aiRepository.generateConceptArt(prompt, _selectedImageSize.value)
                _aiState.value = AiPanelUiState.ImageLoaded(res)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _aiState.value = AiPanelUiState.Error(e.localizedMessage ?: "Image generation failed.")
            }
        }
    }

    fun onKeyDown(keyCode: Int): Boolean {
        val sim = _activeSimulation.value ?: return false
        when (keyCode) {
            android.view.KeyEvent.KEYCODE_W -> sim.inputForward = 1f
            android.view.KeyEvent.KEYCODE_S -> sim.inputForward = -1f
            android.view.KeyEvent.KEYCODE_A -> sim.inputStrafe = -1f
            android.view.KeyEvent.KEYCODE_D -> sim.inputStrafe = 1f
            android.view.KeyEvent.KEYCODE_SPACE -> sim.inputJumpHeld = true
            android.view.KeyEvent.KEYCODE_SHIFT_LEFT, android.view.KeyEvent.KEYCODE_SHIFT_RIGHT -> sim.toggleSprint()
            android.view.KeyEvent.KEYCODE_C -> sim.toggleCrouch()
            android.view.KeyEvent.KEYCODE_Z, android.view.KeyEvent.KEYCODE_X -> sim.toggleLying()
            android.view.KeyEvent.KEYCODE_Q -> sim.toggleWallClimb()
            android.view.KeyEvent.KEYCODE_V -> sim.toggleCameraView()
            android.view.KeyEvent.KEYCODE_F -> sim.triggerEmote()
            android.view.KeyEvent.KEYCODE_E -> sim.setModal(
                if (sim.hudState.value.activeModal == ActiveModal.INVENTORY) ActiveModal.NONE else ActiveModal.INVENTORY
            )
            android.view.KeyEvent.KEYCODE_ESCAPE -> sim.setModal(
                if (sim.hudState.value.activeModal == ActiveModal.PAUSE) ActiveModal.NONE else ActiveModal.PAUSE
            )
            in android.view.KeyEvent.KEYCODE_1..android.view.KeyEvent.KEYCODE_9 -> {
                sim.selectHotbarSlot(keyCode - android.view.KeyEvent.KEYCODE_1)
            }
            else -> return false
        }
        return true
    }

    fun onKeyUp(keyCode: Int): Boolean {
        val sim = _activeSimulation.value ?: return false
        when (keyCode) {
            android.view.KeyEvent.KEYCODE_W, android.view.KeyEvent.KEYCODE_S -> sim.inputForward = 0f
            android.view.KeyEvent.KEYCODE_A, android.view.KeyEvent.KEYCODE_D -> sim.inputStrafe = 0f
            android.view.KeyEvent.KEYCODE_SPACE -> sim.inputJumpHeld = false
            else -> return false
        }
        return true
    }

    override fun onCleared() {
        super.onCleared()
        simLoopJob?.cancel()
        soundEngine.stopMusic()
        multiplayerEngine.disconnect()
    }
}
