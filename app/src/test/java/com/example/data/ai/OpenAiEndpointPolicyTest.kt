package com.example.data.ai

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OpenAiEndpointPolicyTest {
    @Test
    fun remoteEndpointsRequireHttpsAndRejectCredentialsOrCleartextHttp() {
        assertTrue(OpenAiEndpointPolicy.isAllowed("https://api.openai.com/v1"))
        assertTrue(OpenAiEndpointPolicy.isAllowed("https://models.example.edu/openai/v1"))
        assertFalse(OpenAiEndpointPolicy.isAllowed("http://api.openai.com/v1"))
        assertFalse(OpenAiEndpointPolicy.isAllowed("http://example.com/v1"))
        assertFalse(OpenAiEndpointPolicy.isAllowed("https://user:secret@api.openai.com/v1"))
        assertFalse(OpenAiEndpointPolicy.isAllowed("ftp://api.openai.com/v1"))
        assertFalse(OpenAiEndpointPolicy.isAllowed(""))
    }

    @Test
    fun localLoopbackHttpEndpointsAreAllowedAndFlagged() {
        assertTrue(OpenAiEndpointPolicy.isAllowed("http://localhost:11434/v1"))
        assertTrue(OpenAiEndpointPolicy.isLocalHttpEndpoint("http://localhost:11434/v1"))
        assertTrue(OpenAiEndpointPolicy.isAllowed("http://127.0.0.1:8080/v1"))
        assertTrue(OpenAiEndpointPolicy.isLocalHttpEndpoint("http://127.0.0.1:8080/v1"))
        assertTrue(OpenAiEndpointPolicy.isAllowed("http://10.0.2.2:11434/v1"))
        assertFalse(OpenAiEndpointPolicy.isLocalHttpEndpoint("https://api.openai.com/v1"))
    }
}
