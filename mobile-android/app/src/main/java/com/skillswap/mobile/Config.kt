package com.skillswap.mobile

/**
 * ====== SEUL FICHIER A ADAPTER ======
 * Par défaut on utilise "localhost" + `adb reverse` (voir README) : l'émulateur
 * ET un vrai téléphone voient alors Keycloak/Gateway comme le navigateur web
 * (même "issuer" dans le JWT => la Gateway accepte le token).
 */
object Config {
    const val KEYCLOAK_URL = "http://127.0.0.1:8180"
    const val REALM = "skillswap"
    const val CLIENT_ID = "skillswap-mobile"
    const val REDIRECT_URI = "com.skillswap.mobile:/oauth2redirect"

    const val GATEWAY_URL = "http://localhost:8085"

    // Chemins appelés via l'API Gateway (à aligner avec Swagger / application.yml)
    const val SKILLS_PATH = "/api/competences"
    const val CATEGORIES_PATH = "/api/categories"

    const val WELCOME_CREDITS = 3
    const val MAX_SESSION_HOURS = 2
}
