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

package jm.droid.sample.smartcard.ui.commenttree

import android.os.Bundle
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.lifecycle.LifecycleOwner
import androidx.recyclerview.widget.LinearLayoutManager
import jm.droid.lib.model.CommentNode
import jm.droid.lib.smartadapter.ISmartAdapter
import jm.droid.lib.smartadapter.tree.SmartTreeController
import jm.droid.lib.smartadapter.tree.TreeNode
import jm.droid.sample.smartcard.AbsBindingFragment
import jm.droid.sample.smartcard.R
import jm.droid.sample.smartcard.cards.CommentReplyCard
import jm.droid.sample.smartcard.cards.CommentReplyItem
import jm.droid.sample.smartcard.cards.CommentRootCard
import jm.droid.sample.smartcard.cards.CommentRootItem
import jm.droid.sample.smartcard.cards.CommentTreeEvent
import jm.droid.sample.smartcard.cards.DemoCardEvent
import jm.droid.sample.smartcard.cards.DemoError
import jm.droid.sample.smartcard.cards.DemoLoading
import jm.droid.sample.smartcard.cards.EmptyStateCard
import jm.droid.sample.smartcard.cards.ErrorStateCard
import jm.droid.sample.smartcard.cards.LoadingStateCard
import jm.droid.sample.smartcard.databinding.FragmentDemoListBinding
import jm.droid.sample.smartcard.network.IServerApi
import jm.droid.sample.smartcard.network.NetUtil
import jm.droid.sample.smartcard.network.parseDemoData
import jm.droid.sample.smartcard.ui.configureActions
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

class CommentTreeFragment : AbsBindingFragment<FragmentDemoListBinding>() {
    private val api = NetUtil.create(IServerApi::class.java)
    private val adapter: ISmartAdapter by lazy {
        ISmartAdapter.Builder.with(requireContext())
            .register(CommentRootCard())
            .register(CommentReplyCard())
            .register(LoadingStateCard())
            .register(ErrorStateCard())
            .emptyDelegate(EmptyStateCard())
            .addCardEventListener { event, _, _ ->
                when (event) {
                    is CommentTreeEvent.Toggle -> {
                        if (treeController.toggle(event.key)) updateStatus(currentBinding)
                    }
                    DemoCardEvent.Retry -> currentBinding?.let { load(it, updated = false) }
                }
            }
            .stableIds()
            .build()
    }
    private val treeController by lazy { SmartTreeController(adapter) }
    private var currentBinding: FragmentDemoListBinding? = null
    private var loadJob: Job? = null
    private var rootCount = 0

    override fun createViewBinding(
        inflater: LayoutInflater,
        parent: ViewGroup?,
    ): FragmentDemoListBinding {
        return FragmentDemoListBinding.inflate(inflater, parent, false)
    }

    override fun setupData(binding: FragmentDemoListBinding, owner: LifecycleOwner) = Unit

    override fun setupView(binding: FragmentDemoListBinding, savedInstanceState: Bundle?) {
        currentBinding = binding
        binding.description.setText(R.string.demo_comment_tree_description)
        binding.list.layoutManager = LinearLayoutManager(requireContext())
        binding.list.adapter = adapter.adapter
        binding.configureActions(
            "Expand all" to {
                treeController.expandAll()
                updateStatus(binding)
            },
            "Collapse all" to {
                treeController.collapseAll()
                updateStatus(binding)
            },
            "Refresh" to { load(binding, updated = true) },
            "Reset" to { load(binding, updated = false) },
        )
        load(binding, updated = false)
    }

    override fun onDestroyView() {
        loadJob?.cancel()
        currentBinding = null
        super.onDestroyView()
    }

    private fun load(binding: FragmentDemoListBinding, updated: Boolean) {
        loadJob?.cancel()
        adapter.submitData(listOf(DemoLoading))
        binding.status.setText(R.string.demo_requesting)
        loadJob = viewLifecycleScope.launch {
            runCatching {
                val response = if (updated) api.demoCommentTreeUpdated() else api.demoCommentTree()
                response.parseDemoData().filterIsInstance<CommentNode>()
            }.onSuccess { comments ->
                rootCount = comments.size
                treeController.submit(
                    roots = comments.map { toTreeNode(it, depth = 0) },
                    preserveExpansion = updated,
                    initialExpandedKeys = setOf(1000),
                ) { updateStatus(binding) }
            }.onFailure { error ->
                val message = error.message ?: getString(R.string.demo_load_failed)
                adapter.submitData(listOf(DemoError(message)))
                binding.status.text = message
            }
        }
    }

    private fun toTreeNode(node: CommentNode, depth: Int): TreeNode {
        val item: Any = if (depth == 0) {
            CommentRootItem(
                key = node.key,
                author = node.author,
                message = node.message,
                likes = node.likes,
                replyCount = node.children.size,
            )
        } else {
            CommentReplyItem(
                key = node.key,
                author = node.author,
                message = node.message,
                likes = node.likes,
                depth = depth,
                replyCount = node.children.size,
            )
        }
        return TreeNode(
            key = node.key,
            item = item,
            children = node.children.map { toTreeNode(it, depth + 1) },
        )
    }

    private fun updateStatus(binding: FragmentDemoListBinding?) {
        binding?.status?.text = getString(
            R.string.demo_comment_tree_status,
            rootCount,
            treeController.visibleItems.size,
        )
    }
}
