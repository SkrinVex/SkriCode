package su.SkrinVex.SkriCode.engine

import android.content.Context
import su.SkrinVex.SkriCode.engine.compiler.CompiledBlock
import su.SkrinVex.SkriCode.engine.SimEngine.TABLE_SERIALIZER

/** Данные: переменные, таблицы, сохранение/загрузка между запусками. Возвращает false, если инструкция не из этой группы. */
internal suspend fun ExecContext.execDataOp(inst: CompiledBlock): Boolean {
    when (inst) {
        is CompiledBlock.SetVar -> {
            val value = inst.valueExpr.evalString(vars, evalScope)
            vars[inst.name] = value
            log += "  ${inst.name} = $value"
        }

        is CompiledBlock.TableSet -> {
            val tName = inst.tableExpr.evalString(vars, evalScope).trim()
            val key = inst.keyExpr.evalString(vars, evalScope)
            val value = inst.valueExpr.evalString(vars, evalScope)
            if (tName.isNotBlank()) {
                tables.getOrPut(tName) { mutableMapOf() }[key] = value
                onUpdate?.invoke()
            }
        }

        is CompiledBlock.TableGet -> {
            val tName = inst.tableExpr.evalString(vars, evalScope).trim()
            val key = inst.keyExpr.evalString(vars, evalScope)
            if (tName.isNotBlank() && inst.varName.isNotBlank()) {
                val value = tables[tName]?.get(key) ?: ""
                vars[inst.varName] = value
            }
        }

        is CompiledBlock.SaveVar -> {
            val ctx = appContext
            val key = inst.keyExpr.evalString(vars, evalScope)
            val value = inst.valueExpr.evalString(vars, evalScope)
            if (ctx != null && key.isNotBlank()) {
                val toStore = if (inst.encrypt) {
                    val cipherKey = SaveCrypto.getKey(ctx, projectName)
                    if (cipherKey != null) SaveCrypto.encrypt(value, cipherKey) else value
                } else value
                ctx.getSharedPreferences(SimEngine.SAVES_PREFS, Context.MODE_PRIVATE).edit().putString(key, toStore).apply()
            }
        }

        is CompiledBlock.LoadVar -> {
            val ctx = appContext
            val key = inst.keyExpr.evalString(vars, evalScope)
            if (ctx != null && key.isNotBlank() && inst.varName.isNotBlank()) {
                val prefs = ctx.getSharedPreferences(SimEngine.SAVES_PREFS, Context.MODE_PRIVATE)
                val raw = prefs.getString(key, null)
                val defaultVal = inst.defaultExpr.evalString(vars, evalScope)
                val value = if (raw == null) {
                    defaultVal
                } else if (inst.encrypt) {
                    val cipherKey = SaveCrypto.getKey(ctx, projectName)
                    if (cipherKey != null) SaveCrypto.decrypt(raw, cipherKey) ?: defaultVal else raw
                } else raw
                vars[inst.varName] = value
            }
        }

        is CompiledBlock.SaveTable -> {
            val ctx = appContext
            val key = inst.keyExpr.evalString(vars, evalScope)
            val tName = inst.tableExpr.evalString(vars, evalScope).trim()
            if (ctx != null && key.isNotBlank() && tName.isNotBlank()) {
                val tbl = tables[tName] ?: emptyMap<String, String>()
                val json = su.SkrinVex.SkriCode.data.ProjectJson.json.encodeToString(TABLE_SERIALIZER, tbl)
                val toStore = if (inst.encrypt) {
                    val cipherKey = SaveCrypto.getKey(ctx, projectName)
                    if (cipherKey != null) SaveCrypto.encrypt(json, cipherKey) else json
                } else json
                ctx.getSharedPreferences(SimEngine.SAVES_PREFS, Context.MODE_PRIVATE).edit().putString("__table__$key", toStore).apply()
            }
        }

        is CompiledBlock.LoadTable -> {
            val ctx = appContext
            val key = inst.keyExpr.evalString(vars, evalScope)
            val tName = inst.tableExpr.evalString(vars, evalScope).trim()
            if (ctx != null && key.isNotBlank() && tName.isNotBlank()) {
                val prefs = ctx.getSharedPreferences(SimEngine.SAVES_PREFS, Context.MODE_PRIVATE)
                val raw = prefs.getString("__table__$key", null)
                if (raw != null) {
                    val json = if (inst.encrypt) {
                        val cipherKey = SaveCrypto.getKey(ctx, projectName)
                        if (cipherKey != null) SaveCrypto.decrypt(raw, cipherKey) ?: "" else raw
                    } else raw
                    val loaded: Map<String, String> = runCatching {
                        su.SkrinVex.SkriCode.data.ProjectJson.json.decodeFromString(TABLE_SERIALIZER, json)
                    }.getOrDefault(emptyMap())
                    tables.getOrPut(tName) { mutableMapOf() }.putAll(loaded)
                    onUpdate?.invoke()
                }
            }
        }
        else -> return false
    }
    return true
}
