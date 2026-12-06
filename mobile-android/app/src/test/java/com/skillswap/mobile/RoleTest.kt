package com.skillswap.mobile

import com.skillswap.mobile.data.messageDepuisReponse
import com.skillswap.mobile.data.roleApplicatif
import org.junit.Assert.assertEquals
import org.junit.Test

class RoleTest {
    @Test fun `le role le plus eleve l'emporte`() {
        assertEquals("ADMIN", roleApplicatif(setOf("ETUDIANT", "MODERATEUR", "ADMIN")))
        assertEquals("MODERATEUR", roleApplicatif(setOf("ETUDIANT", "MODERATEUR")))
        assertEquals("MODERATEUR", roleApplicatif(setOf("MODERATOR")))
    }

    @Test fun `sans role connu l'utilisateur est un etudiant`() {
        assertEquals("ETUDIANT", roleApplicatif(emptySet()))
        assertEquals("ETUDIANT", roleApplicatif(setOf("offline_access")))
    }

    @Test fun `le message du backend est repris tel quel`() {
        assertEquals("Solde insuffisant", messageDepuisReponse(400, """{"message":"Solde insuffisant"}"""))
        assertEquals("Action non autorisée.", messageDepuisReponse(403, ""))
    }
}
