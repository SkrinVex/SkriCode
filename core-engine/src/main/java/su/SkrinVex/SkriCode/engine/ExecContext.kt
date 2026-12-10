package su.SkrinVex.SkriCode.engine

import androidx.compose.ui.graphics.Color

/**
 * Состояние одного прогона скомпилированного скрипта в [SimEngine.executeCompiled].
 * Обработчики инструкций (ExecObjects/ExecPhysics/ExecEffects/ExecData/ExecSound)
 * — extension-функции над ним. Имена полей совпадают с прежними параметрами
 * executeCompiled, поэтому тела обработчиков читаются так же, как раньше.
 */
internal class ExecContext(
    val vars: MutableMap<String, String>,
    val objects: MutableMap<String, SimObject>,
    val joysticks: MutableMap<String, JoystickState>,
    val tables: MutableMap<String, MutableMap<String, String>>,
    val log: MutableList<String>,
    val errors: MutableList<String>,
    val allowDelay: Boolean,
    val physicsEnabledRef: () -> Boolean,
    val setPhysicsEnabled: (Boolean) -> Unit,
    val cameraRef: Array<SimCamera?>,
    val cameraModifiedRef: BooleanArray,
    val sceneSwitchRef: Array<String?>,
    val particles: MutableList<Particle>,
    val particleEmitters: MutableMap<String, ParticleEmitterState>,
    val screenShakeRef: Array<ScreenShakeState>,
    val screenFlashRef: Array<ScreenFlashState>,
    val backgroundColorRef: Array<Color>,
    val clearFocusRef: LongArray,
    val returnValRef: Array<String?>,
    val callDepth: Int,
    val getLatestState: (() -> SimState)?,
    val deletedObjects: MutableSet<String>,
    val deletedJoysticks: MutableSet<String>,
    val modifiedFields: MutableMap<String, MutableSet<String>>,
    val evalScope: ExprScope,
    val onUpdate: (() -> Unit)?
) {
    val appContext get() = SimEngine.appContext
    val projectName get() = SimEngine.projectName
    val soundManager get() = SimEngine.soundManager

    fun recordError(msg: String) {
        if (msg.isNotBlank() && msg !in errors && errors.size < 50) {
            errors += msg
        }
    }

    fun getObjectsByNameOrTag(nameOrTag: String): List<Pair<String, SimObject>> =
        SimEngine.getMatchingObjects(nameOrTag, objects)

    fun getObjectsOrReport(target: String, blockName: String = ""): List<Pair<String, SimObject>> {
        if (target.isBlank()) {
            recordError("Не указано имя объекта${if (blockName.isNotBlank()) " (блок $blockName)" else ""}")
            return emptyList()
        }
        val targets = getObjectsByNameOrTag(target)
        if (targets.isEmpty()) {
            recordError("Объект «$target» не найден в симуляции")
        }
        return targets
    }

    fun checkSpriteOrReport(spriteName: String, blockName: String = "") {
        if (spriteName.isNotBlank() && ExprEval.sprites.none { it.name == spriteName }) {
            recordError("Спрайт «$spriteName» не найден в ресурсах проекта")
        }
    }
}
