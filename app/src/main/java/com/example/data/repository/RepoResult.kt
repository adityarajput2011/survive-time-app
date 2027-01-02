package com.example.data.repository

sealed class RepoResult<out T> {
  data class Success<T>(val data: T) : RepoResult<T>()
  data class Error(
    val message: String,
    val isUnauthorized: Boolean = false,
    val debugContext: String? = null,
  ) : RepoResult<Nothing>()
}
