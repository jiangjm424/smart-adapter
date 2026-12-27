/*
 * Copyright 2026 The Jmdroid Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package jm.droid.lib.smartadapter

import android.util.Log
import jm.droid.lib.smartadapter.core.ItemViewDelegate
import jm.droid.lib.smartadapter.core.Type

private const val TAG = "SmartAdapterBuilder"

abstract class SmartAdapterBuilder<SELF : SmartAdapterBuilder<SELF>> protected constructor(
    protected val config: SmartAdapterBuilderConfig,
) : SmartAdapterDelegateRegistry {
    inline fun <reified T : Any> stickyDelegate(delegate: ItemViewDelegate<T, *>): SELF {
        return stickyDelegate(T::class.java, delegate)
    }

    fun <T : Any> stickyDelegate(clazz: Class<T>, delegate: ItemViewDelegate<T, *>): SELF {
        if (config.stickyCardDelegate != null) {
            Log.w(TAG, "sticky ${config.stickyCardDelegate} will be replaced by $clazz")
        }
        config.stickyCardDelegate = clazz
        return register(clazz, delegate)
    }

    inline fun <reified T : Any> register(delegate: ItemViewDelegate<T, *>): SELF {
        return register(T::class.java, delegate)
    }

    fun <T : Any> register(clazz: Class<T>, delegate: ItemViewDelegate<T, *>): SELF {
        registerDelegate(clazz, delegate)
        return self()
    }

    override fun <T : Any> registerDelegate(
        clazz: Class<T>,
        delegate: ItemViewDelegate<T, *>,
    ) {
        if (config.types.unregister(clazz)) {
            Log.w(TAG, "The type ${clazz.simpleName} you originally registered is now overwritten.")
        }
        config.types.register(Type(clazz, delegate))
    }

    fun addCardEventListener(listener: ItemViewDelegate.OnCardEvent): SELF {
        config.onCardEvent = listener
        return self()
    }

    /**
     * 在主线程绑定未注册类型的兜底卡片时回调，重复绑定会重复通知。
     * position 是包含 Header 的 Adapter 位置，item 是业务传入的原始对象。
     * 回调中应只记录或上报问题，不要同步修改列表；回调异常由业务处理。
     */
    fun onMissingDelegate(listener: (position: Int, item: Any) -> Unit): SELF {
        config.types.onMissingDelegate = listener
        return self()
    }

    @Suppress("UNCHECKED_CAST")
    private fun self(): SELF = this as SELF
}
