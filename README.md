# ANALYST FOOD

Application mobile Android (Kotlin + Jetpack Compose + Material Design 3) de suivi nutritionnel intelligent assisté par reconnaissance photo par IA.

## Fonctionnalités principales

- **Authentification sécurisée** : Connexion Google via Jetpack Credential Manager et Firebase Authentication, avec isolation complète des données par utilisateur.
- **Profil & Objectifs nutritionnels** : Questionnaire initial (sexe, âge, poids actuel, taille, poids souhaité, niveau d'activité physique, objectif personnel) estimant les besoins caloriques quotidiens, les macronutriments (protéines, glucides, lipides) et l'hydratation. Modifiable à tout moment.
- **Tableau de bord (Accueil)** : Anneau de progression calorique animé, jauges de macronutriments, suivi d'hydratation (+250 ml), repas regroupés par moment (Petit-déjeuner, Déjeuner, Dîner, Collations) et raccourcis rapides.
- **Scanner alimentaire IA (onglet central)** : Capture directe avec CameraX ou import depuis la galerie via le sélecteur photo Android sans permission de stockage (`PickVisualMedia`). L'IA multimodale (Firebase AI Logic / Gemini) identifie les aliments visibles (cuisine internationale, ivoirienne et africaine), estime les portions en grammes et les valeurs nutritionnelles approximatives tout en affichant systématiquement les incertitudes. L'utilisateur peut modifier chaque aliment/portion, supprimer, ajouter manuellement ou depuis la base alimentaire, relancer l'analyse et valider.
- **Base de données alimentaires** : Catalogue international et ouest-africain/ivoirien (*Attiéké, Foutou banane, Foutou igname, Alloco, Placali, Garba, Riz gras, Sauce graine, Sauce arachide, Kedjenou, Poisson braisé, Poulet braisé, Igname bouillie, Banane plantain*, etc.) mis en cache localement avec Room, plus aliments personnalisés synchronisés dans Cloud Firestore.
- **Journal alimentaire (Historique)** : Filtres Jour / Semaine / Mois, bilans caloriques et macros, modification des portions ou suppression des repas.
- **Recettes intelligentes (Recettes)** : Recettes curées, favoris synchronisés et génération de recettes personnalisées par IA avec filtres (moment du repas, recettes africaines, végétariennes, riches en protéines, faibles en calories) et ajout direct au journal.
- **Statistiques, Rappels & Confidentialité (Profil)** : Courbe d'évolution du poids, graphique hebdomadaire des calories, rappels périodiques via WorkManager, suivi de l'offre Freemium (5 scans IA gratuits par jour) et suppression complète du compte et des données.

## Architecture technique

- **UI** : Jetpack Compose, Material Design 3, polices locales `Outfit` & `Plus Jakarta Sans`, palette `#FF9868` / `#F6A77D` / `#FAF8F3` / `#202020` / `#EAE8E1`.
- **État & Données** : MVVM (`AnalystFoodViewModel`), `StateFlow`, Room (`AnalystFoodRoomDatabase`) pour le cache hors ligne du catalogue alimentaire, Cloud Firestore (base nommée dédiée) avec règles de sécurité zéro-confiance (`firestore.rules`).
- **IA & Sécurité** : Firebase AI Logic (`Firebase.ai`) protégé par Firebase App Check (`DebugAppCheckProviderFactory` en debug, `RecaptchaAppCheckProviderFactory` en release).
- **Caméra & Rappels** : CameraX (`camera-camera2`, `camera-lifecycle`, `camera-view`), Coil, WorkManager.

## Vérification et compilation

- **Compilation Android** : `./gradlew :app:compileDebugKotlin` ou `./gradlew :app:assembleDebug`
- **Tests des règles Firestore** : `FIRESTORE_EMULATOR_HOST="127.0.0.1:8085" node --test firestore.test.js`

## Avertissement

Les valeurs nutritionnelles calculées à partir d'une photographie ou de formules générales sont des estimations indicatives et ne remplacent pas un avis médical ou diététique professionnel.
