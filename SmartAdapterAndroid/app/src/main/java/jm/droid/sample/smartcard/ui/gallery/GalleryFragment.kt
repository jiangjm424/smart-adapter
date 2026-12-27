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

package jm.droid.sample.smartcard.ui.gallery

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import androidx.recyclerview.widget.DefaultItemAnimator
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import jm.droid.lib.model.DemoTreeNode
import jm.droid.lib.smartadapter.ISmartAdapter
import jm.droid.sample.smartcard.smartadapter.generated.registerAllGeneratedDelegates
import jm.droid.lib.smartadapter.tree.SmartTreeController
import jm.droid.lib.smartadapter.tree.TreeGroupBackgroundDecoration
import jm.droid.lib.smartadapter.tree.TreeNode
import jm.droid.sample.smartcard.AbsBindingFragment
import jm.droid.sample.smartcard.R
import jm.droid.sample.smartcard.cards.DemoCardEvent
import jm.droid.sample.smartcard.cards.TreeDemoItem
import jm.droid.sample.smartcard.databinding.FragmentDemoListBinding
import jm.droid.sample.smartcard.network.IServerApi
import jm.droid.sample.smartcard.network.NetUtil
import jm.droid.sample.smartcard.network.parseDemoData
import jm.droid.sample.smartcard.ui.configureActions
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

class GalleryFragment : TreeDemoFragment() {
    override val grouped: Boolean = false
}

class GroupedGalleryFragment : TreeDemoFragment() {
    override val grouped: Boolean = true
}

abstract class TreeDemoFragment : AbsBindingFragment<FragmentDemoListBinding>() {

    protected abstract val grouped: Boolean

    private val api = NetUtil.create(IServerApi::class.java)
    private val adapter: ISmartAdapter by lazy {
        ISmartAdapter.Builder.with(requireContext())
            .registerAllGeneratedDelegates()
            .addCardEventListener { event, _, _ ->
                if (event is DemoCardEvent.TreeItemClicked) {
                    if (treeController.toggle(event.key)) {
                        updateStatus(currentBinding)
                    }
                }
            }
            .build()
    }
    private val treeController: SmartTreeController by lazy { SmartTreeController(adapter) }
    private var currentBinding: FragmentDemoListBinding? = null

    override fun createViewBinding(
        inflater: LayoutInflater,
        parent: ViewGroup?,
    ): FragmentDemoListBinding {
        return FragmentDemoListBinding.inflate(inflater, parent, false)
    }

    override fun setupData(binding: FragmentDemoListBinding, owner: LifecycleOwner) = Unit

    override fun setupView(binding: FragmentDemoListBinding, savedInstanceState: Bundle?) {
        currentBinding = binding
        binding.description.setText(
            if (grouped) R.string.demo_grouped_tree_description else R.string.demo_tree_description,
        )
        binding.list.layoutManager = LinearLayoutManager(requireContext())
        binding.list.adapter = adapter.adapter
        if (grouped) {
            binding.list.itemAnimator = GroupRevealItemAnimator()
            addGroupBackground(binding)
        }
        binding.configureActions(
            "Expand all" to {
                treeController.expandAll()
                updateStatus(binding)
            },
            "Collapse all" to {
                treeController.collapseAll()
                updateStatus(binding)
            },
            "Reset" to { loadTree(binding) },
        )
        loadTree(binding)
    }

    private fun addGroupBackground(binding: FragmentDemoListBinding) {
        val density = resources.displayMetrics.density
        val background = GradientDrawable().apply {
            setColor(ContextCompat.getColor(requireContext(), R.color.white))
            setStroke(
                (2 * density).roundToInt(),
                ContextCompat.getColor(requireContext(), R.color.stroke),
            )
            cornerRadius = 12 * density
        }
        binding.list.addItemDecoration(
            TreeGroupBackgroundDecoration(
                treeController = treeController,
                background = background,
                horizontalInset = (16 * density).roundToInt(),
                clipChildrenToGroupBounds = true,
            ),
        )
    }

    override fun onDestroyView() {
        currentBinding = null
        super.onDestroyView()
    }

    private fun loadTree(binding: FragmentDemoListBinding) {
        viewLifecycleScope.launch {
            runCatching {
                api.demoTree().parseDemoData().filterIsInstance<DemoTreeNode>().map(::toTreeNode)
            }
                .onSuccess { nodes ->
                    treeController.submit(
                        roots = nodes,
                        preserveExpansion = false,
                        initialExpandedKeys = setOf(100),
                    ) {
                        updateStatus(binding)
                    }
                }
                .onFailure { binding.status.text = it.message }
        }
    }

    private fun toTreeNode(node: DemoTreeNode): TreeNode {
        return TreeNode(
            key = node.key,
            item = treeItem(node.key, node.text),
            children = node.children.map(::toTreeNode),
        )
    }

    private fun treeItem(key: Int, text: String): TreeDemoItem {
        return TreeDemoItem(key, text, grouped)
    }

    private fun updateStatus(binding: FragmentDemoListBinding?) {
        binding?.status?.text = getString(
            R.string.demo_tree_status,
            treeController.visibleItems.size,
        )
    }
}

private class GroupRevealItemAnimator : DefaultItemAnimator() {
    private val pendingRemovals = mutableListOf<RecyclerView.ViewHolder>()
    private val runningRemovals = mutableMapOf<RecyclerView.ViewHolder, ValueAnimator>()

    override fun animateAdd(holder: RecyclerView.ViewHolder): Boolean {
        endAnimation(holder)
        holder.itemView.alpha = 1f
        holder.itemView.clipBounds = null
        dispatchAddFinished(holder)
        return false
    }

    override fun animateRemove(holder: RecyclerView.ViewHolder): Boolean {
        endAnimation(holder)
        holder.itemView.alpha = 1f
        pendingRemovals += holder
        return true
    }

    override fun runPendingAnimations() {
        super.runPendingAnimations()
        val removals = pendingRemovals.toList()
        pendingRemovals.clear()
        removals.forEach(::startRemoval)
    }

    override fun endAnimation(holder: RecyclerView.ViewHolder) {
        val wasPending = pendingRemovals.remove(holder)
        val animator = runningRemovals.remove(holder)
        animator?.removeAllListeners()
        animator?.cancel()
        if (wasPending || animator != null) {
            holder.itemView.alpha = 1f
            holder.itemView.clipBounds = null
            dispatchRemoveFinished(holder)
        }
        super.endAnimation(holder)
    }

    override fun endAnimations() {
        val hadCustomAnimations = pendingRemovals.isNotEmpty() || runningRemovals.isNotEmpty()
        val defaultAnimatorWasRunning = super.isRunning()
        pendingRemovals.toList().forEach(::finishRemoval)
        runningRemovals.keys.toList().forEach(::finishRemoval)
        super.endAnimations()
        if (hadCustomAnimations && !defaultAnimatorWasRunning) {
            dispatchAnimationsFinished()
        }
    }

    override fun isRunning(): Boolean {
        return pendingRemovals.isNotEmpty() || runningRemovals.isNotEmpty() || super.isRunning()
    }

    private fun startRemoval(holder: RecyclerView.ViewHolder) {
        dispatchRemoveStarting(holder)
        val animator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = moveDuration
            addListener(
                object : AnimatorListenerAdapter() {
                    override fun onAnimationEnd(animation: Animator) {
                        if (runningRemovals[holder] !== this@apply) return
                        runningRemovals.remove(holder)
                        holder.itemView.alpha = 1f
                        holder.itemView.clipBounds = null
                        dispatchRemoveFinished(holder)
                        if (!isRunning) dispatchAnimationsFinished()
                    }
                },
            )
        }
        runningRemovals[holder] = animator
        animator.start()
    }

    private fun finishRemoval(holder: RecyclerView.ViewHolder) {
        val wasPending = pendingRemovals.remove(holder)
        val animator = runningRemovals.remove(holder)
        animator?.removeAllListeners()
        animator?.cancel()
        if (wasPending || animator != null) {
            holder.itemView.alpha = 1f
            holder.itemView.clipBounds = null
            dispatchRemoveFinished(holder)
        }
    }
}
