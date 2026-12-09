package com.myperfectoutfit.ui.viewmodel

class ChatSessionContext {
    private val _loadedBlocks = mutableMapOf<String, String>()
    val loadedBlocks: Map<String, String> get() = _loadedBlocks

    private val _activeAnchorItems = mutableListOf<String>()
    val activeAnchorItems: List<String> get() = _activeAnchorItems

    fun addBlock(key: String, content: String) {
        _loadedBlocks[key] = content
        // Sliding window pruning: keep max 5 blocks
        if (_loadedBlocks.size > 5) {
            val oldestKey = _loadedBlocks.keys.first()
            _loadedBlocks.remove(oldestKey)
        }
    }

    fun updateAnchors(newAnchors: List<String>) {
        for (anchor in newAnchors) {
            if (anchor.isNotBlank() && !_activeAnchorItems.contains(anchor)) {
                _activeAnchorItems.add(anchor)
                if (_activeAnchorItems.size > 10) {
                    _activeAnchorItems.removeAt(0)
                }
            }
        }
    }

    fun getSerializedContext(): String {
        if (_loadedBlocks.isEmpty()) return "Sin contexto previo cargado en la sesión."
        val sb = StringBuilder("--- CONTEXTO ACUMULADO DE SESIÓN ---\n")
        _loadedBlocks.forEach { (k, v) ->
            sb.append("[$k]:\n$v\n\n")
        }
        if (_activeAnchorItems.isNotEmpty()) {
            sb.append("Prendas Ancla Activas: ${_activeAnchorItems.joinToString(", ")}\n")
        }
        return sb.toString()
    }
}
