# Mestounes

**Mestounes** est une application Android pour écouter de la musique.  
Elle lit d'abord les fichiers MP3 enregistrés sur votre téléphone, et peut aussi se connecter à un serveur pour synchroniser ou écouter d'autres morceaux.

---

## Ce que fait l'application

- **Musique du téléphone** : scanne automatiquement votre dossier de musique (par défaut `/storage/emulated/0/Music`) pour trouver vos `.mp3` et lire leurs infos (titre, artiste, album, année, genre, durée…).
- **Lecteur audio** : lit la musique en arrière-plan (avec pause automatique si on débranche les écouteurs), avec un mini-lecteur en bas de l'écran et un grand lecteur quand on le glisse vers le haut.
- **7 onglets pour naviguer** :
  - **Favorites** : vos pistes, albums, artistes, genres et playlists favoris.
  - **Playlists** : vos playlists personnelles et celles du serveur (création, tri, modification de l'ordre des morceaux, suppression).
  - **Artists** : liste des artistes avec leur discographie et leurs chansons.
  - **Albums** : affichage en liste, petite grille, grande grille ou carrousel par artiste.
  - **Tracks** : toutes vos chansons, triables par nom ou année, avec défilement rapide.
  - **Genres** : vos musiques classées par genre.
  - **Folders** : la liste des dossiers contenant vos musiques.
- **Compte et serveur** : possibilité de se connecter/créer un compte, synchroniser la bibliothèque (en Wi-Fi uniquement si voulu), écouter en streaming les morceaux absents du téléphone, et envoyer les statistiques d'écoute au serveur.
- **Paramètres et thèmes** : choix du dossier local, de l'adresse du serveur, du comportement de la file d'attente, et de 4 thèmes (Système, Clair, Sombre ou Mestounes).

---

## Organisation du code

Tout le code principal se trouve dans `app/src/main/java/dev/lefredy/mestounes/` :

- **`MainActivity.kt`** : démarre l'application et demande la permission d'accéder aux fichiers audio.
- **`MediaService.kt`** : gère la lecture audio en arrière-plan (avec ExoPlayer / Media3).
- **`DistantSourceService.kt`** : lance la synchronisation avec le serveur en arrière-plan.
- **`core/`** : représente les éléments de base de la musique (`Track`, `Album`, `Artist`, `Genre`, `Directory`, `Playlist`, `PlaySession`, favoris et tri).
- **`modules/`** : la logique principale :
  - `FileProvider.kt` : cherche les MP3 sur le téléphone et trouve où lire chaque chanson (fichier local ou lien serveur).
  - `MediaPlayer.kt` : contrôle la lecture (play, pause, suivant, précédent, file d'attente).
  - `PlaySessionListener.kt` : suit ce qui est écouté pour envoyer les statistiques au serveur.
  - `AuthManager.kt` : gère la connexion et l'inscription au serveur.
  - `DistantSource.kt` : récupère les morceaux et playlists depuis le serveur.
- **`registry/`** : base de données locale (Room) pour garder en mémoire les morceaux, playlists et favoris (`LocalLibrary.kt`, `LibraryDatabase.kt`, `dao/`, `entity/`).
- **`storage/`** : sauvegarde les réglages et les infos de connexion de manière sécurisée (`SettingsPreferences.kt`, `Stockage.kt`).
- **`ui/`** : tous les écrans de l'application (onglets, lecteur, paramètres, fenêtre de connexion, listes, icônes et thèmes).
- **`utils/`** : petits outils pour gérer les événements internes (`Event.kt`).
- **`viewModel/`** : anciens fichiers gardés temporairement (marqués comme obsolètes).
- **`app/src/test/`** : tests automatiques (tri, filtres, scan des fichiers, playlists, connexion).

---

## Outils principaux utilisés

- **Kotlin** & **Jetpack Compose** (interface graphique Android)
- **Media3 / ExoPlayer** (lecture audio)
- **KTagLib** (lecture des infos des fichiers MP3)
- **Room** (base de données locale)

---

## Lancer ou tester le projet

Depuis la racine du projet :

```bash
# Compiler l'application
./gradlew assembleDebug

# Lancer les tests
./gradlew test
```

*(Sous Windows PowerShell, utilisez `.\gradlew.bat`.)*

---

## À noter

Quelques parties sont encore en cours de finition dans le code :
- La barre de recherche et l'ouverture détaillée d'un dossier ne sont pas encore reliées à un écran.
- Les tris *Recent* et *Most Played* de l'onglet **Tracks** n'ordonnent pas encore la liste.
- Certaines pochettes affichent encore une icône simple par défaut.

## Licence

Projet sous licence **MIT** (voir `LICENSE`).
