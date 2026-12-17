/*
 * Copyright 2026 Davils
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.davils.kaddon.loader.fixture

import com.davils.kaddon.core.addon.Addon
import com.davils.kaddon.core.addon.AddonEntry
import kotlinx.io.bytestring.ByteString
import java.lang.classfile.ClassBuilder
import java.lang.classfile.ClassFile
import java.lang.classfile.CodeBuilder
import java.lang.constant.ClassDesc
import java.lang.constant.ConstantDescs
import java.lang.constant.MethodTypeDesc

internal const val ADDON_METHOD: String = "addon"
internal const val TOUCH_METHOD: String = "touch"

private val PROBES: ClassDesc = ClassDesc.of(Probes::class.java.name)
private val ADDON: ClassDesc = ClassDesc.of(Addon::class.java.name)
private val ENTRY: ClassDesc = ClassDesc.of(AddonEntry::class.java.name)
private val ADDON_OF: MethodTypeDesc = MethodTypeDesc.of(ADDON, ConstantDescs.CD_String)
private val RETURNS_ADDON: MethodTypeDesc = MethodTypeDesc.of(ADDON)
private val RETURNS_CLASS: MethodTypeDesc = MethodTypeDesc.of(ConstantDescs.CD_Class)

internal fun entryClass(name: String, id: String, shape: EntryShape = EntryShape.Valid): ByteString =
    classOf(name) { builder ->
        builder.withFlags(shape.flags or ClassFile.ACC_SUPER)
        if (shape.isEntry) builder.withInterfaceSymbols(ENTRY)
        builder.withMethodBody(ConstantDescs.INIT_NAME, ConstantDescs.MTD_void, shape.constructorFlags) { code ->
            constructed(code)
            if (shape.isFailing) code.invokestatic(PROBES, "fail", ConstantDescs.MTD_void)
            code.return_()
        }
        builder.withMethodBody(ADDON_METHOD, RETURNS_ADDON, ClassFile.ACC_PUBLIC) { code ->
            val pool = code.constantPool()
            code.ldc(pool.stringEntry(id))
            code.invokestatic(PROBES, "addonOf", ADDON_OF)
            code.areturn()
        }
    }

internal fun touchingClass(name: String, target: String): ByteString = classOf(name) { builder ->
    builder.withFlags(ClassFile.ACC_PUBLIC or ClassFile.ACC_SUPER)
    builder.withMethodBody(ConstantDescs.INIT_NAME, ConstantDescs.MTD_void, ClassFile.ACC_PUBLIC) { code ->
        constructed(code)
        code.return_()
    }
    builder.withMethodBody(TOUCH_METHOD, RETURNS_CLASS, ClassFile.ACC_PUBLIC or ClassFile.ACC_STATIC) { code ->
        code.ldc(ClassDesc.of(target))
        code.areturn()
    }
}

internal fun plainClass(name: String): ByteString = touchingClass(name = name, target = name)

internal fun entryOf(className: String): String = className.replace(oldChar = '.', newChar = '/') + ".class"

private fun constructed(code: CodeBuilder) {
    code.aload(0)
    code.invokespecial(ConstantDescs.CD_Object, ConstantDescs.INIT_NAME, ConstantDescs.MTD_void)
}

private fun classOf(name: String, block: (ClassBuilder) -> Unit): ByteString {
    val file = ClassFile.of()
    return ByteString(file.build(ClassDesc.of(name), block))
}
