package su.SkrinVex.SkriCode.engine

import su.SkrinVex.SkriCode.engine.compiler.CompiledBlock

/** Звуки и музыка. Возвращает false, если инструкция не из этой группы. */
internal suspend fun ExecContext.execSoundOp(inst: CompiledBlock): Boolean {
    when (inst) {
        is CompiledBlock.SoundPlay -> {
            val sName = inst.soundExpr.evalString(vars, evalScope)
            val vol = inst.volumeExpr.evalFloat(vars, evalScope, 1f).coerceIn(0f, 1f)
            val loop = inst.loopExpr.evalString(vars, evalScope) == "true"
            val rate = inst.rateExpr.evalFloat(vars, evalScope, 1f).coerceIn(0.5f, 2.0f)
            if (sName.isNotBlank()) soundManager?.playSound(sName, vol, loop, rate)
        }

        is CompiledBlock.SoundStop -> {
            val sName = inst.soundExpr.evalString(vars, evalScope)
            if (sName.isBlank() || sName.equals("all", ignoreCase = true)) soundManager?.stopAllSounds()
            else soundManager?.stopSound(sName)
        }

        is CompiledBlock.MusicPlay -> {
            val sName = inst.trackExpr.evalString(vars, evalScope)
            val vol = inst.volumeExpr.evalFloat(vars, evalScope, 1f).coerceIn(0f, 1f)
            val loop = inst.loopExpr.evalString(vars, evalScope) == "true"
            if (sName.isNotBlank()) soundManager?.playMusic(sName, vol, loop)
        }

        is CompiledBlock.MusicPause -> soundManager?.pauseMusic()

        is CompiledBlock.MusicResume -> soundManager?.resumeMusic()

        is CompiledBlock.MusicStop -> soundManager?.stopMusic()

        is CompiledBlock.MusicVolume -> {
            val vol = inst.volumeExpr.evalFloat(vars, evalScope, 1f).coerceIn(0f, 1f)
            soundManager?.setMusicVolume(vol)
        }
        else -> return false
    }
    return true
}
