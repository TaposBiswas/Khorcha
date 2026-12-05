package com.example.data

import com.example.base.FirestoreEmulatorTestBase
import com.google.firebase.Timestamp
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.tasks.await
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class FirestoreRulesTest : FirestoreEmulatorTestBase() {

    @Test
    fun unauthenticatedAccess_isDenied() = runBlocking {
        auth.signOut()
        try {
            firestore.collection("users").document("user_123").collection("accounts").get().await()
            fail("Expected exception when reading accounts unauthenticated")
        } catch (e: Exception) {
            assertTrue(e.message?.contains("PERMISSION_DENIED") == true || e.message?.contains("permission") == true)
        }
    }

    @Test
    fun authenticatedUser_canCreateAndReadAccounts() = runBlocking {
        val uid = signInTestUser("khorcha_alice@example.com")
        val accountData = mapOf(
            "name" to "bKash Personal",
            "type" to "bKash",
            "initialBalancePoisha" to 500000L,
            "isActive" to true,
            "colorHex" to "#E2136E",
            "iconName" to "bKash",
            "createdAt" to Timestamp.now()
        )

        firestore.collection("users").document(uid).collection("accounts").document("acc_1")
            .set(accountData)
            .await()

        val doc = firestore.collection("users").document(uid).collection("accounts").document("acc_1")
            .get()
            .await()

        assertNotNull(doc)
        assertEquals("bKash Personal", doc.getString("name"))
    }

    @Test
    fun authenticatedUser_cannotAccessOtherUserData() = runBlocking {
        val aliceUid = signInTestUser("alice_khorcha_owner@example.com")
        val accountData = mapOf(
            "name" to "Nagad Wallet",
            "type" to "Nagad",
            "initialBalancePoisha" to 200000L,
            "isActive" to true,
            "createdAt" to Timestamp.now()
        )
        firestore.collection("users").document(aliceUid).collection("accounts").document("acc_nagad")
            .set(accountData)
            .await()

        // Sign in as Bob
        signInTestUser("bob_khorcha_intruder@example.com")
        try {
            firestore.collection("users").document(aliceUid).collection("accounts").document("acc_nagad")
                .get()
                .await()
            fail("Bob should not be able to read Alice's account")
        } catch (e: Exception) {
            assertTrue(e.message?.contains("PERMISSION_DENIED") == true || e.message?.contains("permission") == true)
        }
    }
}
