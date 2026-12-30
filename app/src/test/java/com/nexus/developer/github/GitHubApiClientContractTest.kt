package com.nexus.developer.github

import org.junit.Assert.assertTrue
import org.junit.Test

class GitHubApiClientContractTest {
    @Test(expected = IllegalArgumentException::class)
    fun rejectsBlankToken() {
        GitHubApiClient(" ")
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsOversizedToken() {
        GitHubApiClient("x".repeat(513))
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsInvalidOwnerBeforeNetworkAccess() {
        GitHubApiClient("token").getRepository("../owner", "repo")
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsPathTraversalBeforeNetworkAccess() {
        GitHubApiClient("token").readFile("owner", "repo", "../secrets")
    }

    @Test
    fun acceptsOrdinaryTokenShape() {
        val client = GitHubApiClient("github_pat_example")
        assertTrue(client.toString().isNotBlank())
    }
}
