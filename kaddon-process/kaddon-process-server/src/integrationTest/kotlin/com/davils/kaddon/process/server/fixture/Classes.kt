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

package com.davils.kaddon.process.server.fixture

import com.davils.kaddon.core.addon.Addon
import com.davils.kaddon.core.addon.AddonEntry
import kotlinx.io.bytestring.ByteString
import java.lang.classfile.ClassFile
import java.lang.constant.ClassDesc
import java.lang.constant.ConstantDescs
import java.lang.constant.MethodTypeDesc

private val PROBES: ClassDesc = ClassDesc.of(ChildAddons::class.java.name)
private val ADDON: ClassDesc = ClassDesc.of(Addon::class.java.name)
private val ENTRY: ClassDesc = ClassDesc.of(AddonEntry::class.java.name)
private val ADDON_OF: MethodTypeDesc = MethodTypeDesc.of(ADDON, ConstantDescs.CD_String)
private val RETURNS_ADDON: MethodTypeDesc = MethodTypeDesc.of(ADDON)

internal fun entryClass(name: String, id: String): ByteString {
    val file = ClassFile.of()
    val bytes = file.build(ClassDesc.of(name)) { builder ->
        builder.withFlags(ClassFile.ACC_PUBLIC or ClassFile.ACC_SUPER)
        builder.withInterfaceSymbols(ENTRY)
        builder.withMethodBody(ConstantDescs.INIT_NAME, ConstantDescs.MTD_void, ClassFile.ACC_PUBLIC) { code ->
            code.aload(0)
            code.invokespecial(ConstantDescs.CD_Object, ConstantDescs.INIT_NAME, ConstantDescs.MTD_void)
            code.return_()
        }
        builder.withMethodBody("addon", RETURNS_ADDON, ClassFile.ACC_PUBLIC) { code ->
            val pool = code.constantPool()
            code.ldc(pool.stringEntry(id))
            code.invokestatic(PROBES, "addonOf", ADDON_OF)
            code.areturn()
        }
    }
    return ByteString(bytes)
}

internal fun entryOf(className: String): String = className.replace(oldChar = '.', newChar = '/') + ".class"
