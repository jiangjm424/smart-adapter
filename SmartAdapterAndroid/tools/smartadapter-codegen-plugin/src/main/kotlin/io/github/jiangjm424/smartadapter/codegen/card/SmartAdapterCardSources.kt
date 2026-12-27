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

package io.github.jiangjm424.smartadapter.codegen.card

fun smartAdapterCardSource(
    applicationPackage: String,
    packageName: String,
    cardName: String,
    bindingName: String,
    modelName: String,
    dataType: Int,
): String =
    """
    package $packageName

    import android.content.Context
    import android.view.LayoutInflater
    import android.view.ViewGroup
    import $applicationPackage.databinding.$bindingName
    import $packageName.model.$modelName
    import jm.droid.lib.smartadapter.SmartAdapterDelegate
    import jm.droid.lib.smartadapter.core.ViewBindingDelegate
    import jm.droid.lib.smartadapter.parser.DataParser
    import jm.droid.lib.smartadapter.parser.SmartAdapterParser

    @SmartAdapterDelegate
    class $cardName : ViewBindingDelegate<$modelName, $bindingName>() {
        override fun onCreateViewBinding(context: Context, parent: ViewGroup): $bindingName {
            return $bindingName.inflate(LayoutInflater.from(context), parent, false)
        }

        override fun onConfigViewHolder(holder: Holder<$bindingName>) = Unit

        override fun onBindItem(view: $bindingName, pos: Int, item: $modelName) {
            TODO("Bind card data")
        }
    }

    @SmartAdapterParser($dataType)
    object ${cardName}DataParser : DataParser<$modelName> {
        override fun parse(data: Any): $modelName {
            TODO("Parse data with the application's serialization configuration")
        }
    }
    """.trimIndent()

fun smartAdapterCardModel(packageName: String, modelName: String): String =
    """
    package $packageName.model

    data class $modelName(
        val id: Int,
    )
    """.trimIndent()

fun smartAdapterCardLayout(): String =
    """
    <?xml version="1.0" encoding="utf-8"?>
    <androidx.constraintlayout.widget.ConstraintLayout xmlns:android="http://schemas.android.com/apk/res/android"
        xmlns:app="http://schemas.android.com/apk/res-auto"
        android:layout_width="match_parent"
        android:layout_height="wrap_content">

        <TextView
            android:id="@+id/text"
            android:layout_width="wrap_content"
            android:layout_height="wrap_content"
            android:text="SmartAdapter card"
            app:layout_constraintBottom_toBottomOf="parent"
            app:layout_constraintEnd_toEndOf="parent"
            app:layout_constraintStart_toStartOf="parent"
            app:layout_constraintTop_toTopOf="parent" />
    </androidx.constraintlayout.widget.ConstraintLayout>
    """.trimIndent()
