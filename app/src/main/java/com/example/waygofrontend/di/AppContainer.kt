package com.example.waygofrontend.di

import android.content.Context
import com.example.waygofrontend.data.firebase.FirebaseAuthHelper
import com.example.waygofrontend.data.local.LocalDataSource
import com.example.waygofrontend.data.local.SessionManager
import com.example.waygofrontend.data.remote.AdminTokenStore
import com.example.waygofrontend.data.remote.RemoteDataSource
import com.example.waygofrontend.data.remote.RetrofitClient
import com.example.waygofrontend.data.repository.RepositoryImpl

object AppContainer {

    private lateinit var repository: RepositoryImpl
    private lateinit var remoteDataSource: RemoteDataSource
    private lateinit var sessionManager: SessionManager

    fun init(context: Context) {
        val localDataSource = LocalDataSource.getInstance(context)
        remoteDataSource = RemoteDataSource(RetrofitClient.api)
        val firebaseAuthHelper = FirebaseAuthHelper()
        sessionManager = SessionManager(context)
        AdminTokenStore.token = sessionManager.adminToken()
        repository = RepositoryImpl(localDataSource, remoteDataSource, firebaseAuthHelper, sessionManager)
    }

    fun getRepository(): RepositoryImpl = repository

    fun getRemoteDataSource(): RemoteDataSource = remoteDataSource

    fun getSessionManager(): SessionManager = sessionManager
}
