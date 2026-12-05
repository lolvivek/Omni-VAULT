package com.example

import android.app.Application
import android.content.Context
import com.example.data.agent.AgentRuntime
import com.example.data.agent.ToolRegistry
import com.example.data.local.OmniVaultDatabase
import com.example.data.local.OmniVaultRepository
import com.example.data.network.ChatProviderClient
import com.example.data.network.KaggleClient
import com.example.data.network.MemorySourceClient

class AppContainer(context: Context) {
    private val db = OmniVaultDatabase.getInstance(context)
    private val memorySourceClient = MemorySourceClient()
    private val kaggleClient = KaggleClient()
    val chatProviderClient = ChatProviderClient()

    val repository = OmniVaultRepository(
        context = context.applicationContext,
        db = db,
        memorySourceClient = memorySourceClient,
        kaggleClient = kaggleClient,
    )

    private val toolRegistry = ToolRegistry(db = db, repository = repository)
    val agentRuntime = AgentRuntime(
        db = db,
        repository = repository,
        providerClient = chatProviderClient,
        toolRegistry = toolRegistry,
    )
}

class OmniVaultApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
