package dev.lefredy.mestounes.registry

import androidx.room3.Room
import androidx.room3.Transaction
import dev.lefredy.mestounes.core.*
import dev.lefredy.mestounes.core.Playlist
import dev.lefredy.mestounes.registry.entity.*
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import java.util.UUID

@JvmName("genreFromMap")
private fun GenreAsync(emission: Map<String, Int>) = emission.map(::Genre)
@JvmName("genreFromGenreEntity")
private fun GenreAsync(emission: Iterable<GenreEntity>) = emission.map(::Genre)
@JvmName("trackFromTrackWithArtist")
private fun TrackAsync(emission: Iterable<TrackWithArtist>) = emission.map(::Track)
@JvmName("artistFromArtistItem")
private fun ArtistAsync(emission: Iterable<ArtistItem>) = emission.map(::Artist)
@JvmName("artistFromArtistEntity")
private fun ArtistAsync(emission: Iterable<ArtistEntity>) = emission.map(::Artist)
@JvmName("artistFromString")
private fun ArtistAsync(emission: Iterable<String>) = emission.map(::Artist)
@JvmName("albumFromAlbumEntity")
private fun AlbumAsync(emission: Iterable<AlbumEntity>) = emission.map(::Album)
@JvmName("directoryFromDirectoryEntity")
private fun DirectoryAsync(emission: Iterable<DirectoryEntity>) = emission.map(::Directory)

@OptIn(ExperimentalCoroutinesApi::class)
class LocalLibrary private constructor(
    private val libraryDatabase: LibraryDatabase
) {
    companion object {
        private val instanceDeferred = CompletableDeferred<LocalLibrary>()
        fun require(context: android.content.Context): LocalLibrary {
            try {
                return instanceDeferred.getCompleted()
            } catch (_: Exception) {
                val localLibrary = LocalLibrary(Room.databaseBuilder(
                    context.applicationContext,
                    LibraryDatabase::class.java,
                    "library.db"
                ).fallbackToDestructiveMigration().build())
                instanceDeferred.complete(localLibrary)
                return localLibrary
            }
        }
        suspend fun require(): LocalLibrary {
            return instanceDeferred.await()
        }
        fun get(): LocalLibrary {
            return instanceDeferred.getCompleted()
        }
    }

    suspend fun saveTrack(track: Track) {
        libraryDatabase.trackDao().upsert(track.toTrackEntity())
        // clean and repopulate artists references
        libraryDatabase.artistDao().deleteFromTrack(track.path)
        track.artists.forEachIndexed { index, artist -> libraryDatabase.artistDao().upsert(artist.toArtistEntity(track.path, index)) }
        // repopulate genres and discard leftovers
        track.genres?.forEach { libraryDatabase.genreDao().insert(GenreEntity(track.path, it.name)) }
        track.genres?.let { libraryDatabase.genreDao().deleteUnusedFromTrack(track.path, it.map{g->g.name}.toSet()) }
    }
    
    suspend fun deleteTrack(track: Track) {
        libraryDatabase.trackDao().delete(track.toTrackEntity())
        libraryDatabase.genreDao().deleteFromTrack(track.path)
        libraryDatabase.artistDao().deleteFromTrack(track.path)
    }

    suspend fun getTracks(search: String = "") = libraryDatabase.trackDao().getAll(search).map(::Track)
    fun getTracksAsync(search: String = "") = libraryDatabase.trackDao().getAllAsync(search).map(::TrackAsync)
    fun getTracksAsync(sort: Sort, order: Order, search: String = "") = libraryDatabase.trackDao().getAllAsyncSorted(sort, order, search).map(::TrackAsync)

    suspend fun getTrack(path: String) = libraryDatabase.trackDao().get(path)?.let(::Track)
    fun getTrackAsync(path: String) = libraryDatabase.trackDao().getAsync(path).map{it?.let(::Track)}

    suspend fun getTrackById(uuid: UUID) = libraryDatabase.trackDao().getById(uuid)?.let(::Track)
    fun getTrackAsyncById(uuid: UUID) = libraryDatabase.trackDao().getByIdAsync(uuid).map{it?.let(::Track)}

    suspend fun getTrackRaw(path: String) = libraryDatabase.trackDao().getRaw(path)?.let(::Track)
    fun getTrackRawAsync(path: String) = libraryDatabase.trackDao().getRawAsync(path).map{it?.let(::Track)}

    suspend fun getTracksByAlbum(album: String, albumArtist: String) = libraryDatabase.trackDao().getByAlbumOrdered(album, albumArtist).map(::Track)
    fun getTracksByAlbumAsync(album: String, albumArtist: String) = libraryDatabase.trackDao().getByAlbumOrderedAsync(album, albumArtist).map(::TrackAsync)

    suspend fun getTracksByAlbum(album: Album) = getTracksByAlbum(album.name, album.albumArtist.name)
    fun getTracksByAlbumAsync(album: Album) = getTracksByAlbumAsync(album.name, album.albumArtist.name)

    suspend fun getAlbumsByAlbumArtist(albumArtist: Artist) = libraryDatabase.albumDao().getByAlbumArtist(albumArtist.name).map(::Album)
    fun getAlbumsByAlbumArtistAsync(albumArtist: Artist) = libraryDatabase.albumDao().getByAlbumArtistAsync(albumArtist.name).map(::AlbumAsync)

    suspend fun getAlbums(search: String = "") = libraryDatabase.albumDao().getAll(search).map(::Album)
    fun getAlbumsAsync(search: String = "") = libraryDatabase.albumDao().getAllAsync(search).map(::AlbumAsync)
    fun getAlbumsAsync(sort: Sort, order: Order, search: String = "") = libraryDatabase.albumDao().getAllAsyncSorted(sort, order, search).map(::AlbumAsync)

    suspend fun getAlbum(name: String, albumArtist: Artist) = Album(libraryDatabase.albumDao().get(name, albumArtist.name))
    fun getAlbumAsync(name: String, albumArtist: Artist) = libraryDatabase.albumDao().getAsync(name, albumArtist.name).map(::Album)

    suspend fun getArtists(search: String = "") = libraryDatabase.artistDao().getAll(search).map(::Artist)
    fun getArtistsAsync(search: String = "") = libraryDatabase.artistDao().getAllAsync(search).map(::ArtistAsync)
    fun getArtistsAsync(sort: Sort, order: Order, search: String = "") = libraryDatabase.artistDao().getAllAsyncSorted(sort, order, search).map(::ArtistAsync)

    suspend fun getArtistsFromTrack(track: Track) = libraryDatabase.artistDao().getFromTrack(track.path).map(::Artist)
    fun getArtistsFromTrackAsync(track: Track) = libraryDatabase.artistDao().getFromTrackAsync(track.path).map(::ArtistAsync)

    suspend fun getAlbumArtists(search: String = "") = libraryDatabase.albumDao().getArtists(search).map(::Artist)
    fun getAlbumArtistsAsync(search: String = "") = libraryDatabase.albumDao().getArtistsAsync(search).map(::ArtistAsync)

    suspend fun getEveryArtists(search: String = "") = libraryDatabase.artistDao().getAll(search).union(libraryDatabase.albumDao().getArtists(search)).map(::Artist)
    fun getEveryArtistsAsync(search: String = "") = combine(libraryDatabase.artistDao().getAllAsync(search), libraryDatabase.albumDao().getArtistsAsync(search)){a,b->a.union(b)}.map(::ArtistAsync)

    suspend fun getTracksByArtist(artist: Artist) = libraryDatabase.trackDao().getByArtist(artist.name).map(::Track)
    fun getTracksByArtistAsync(artist: Artist) = libraryDatabase.trackDao().getByArtistAsync(artist.name).map(::TrackAsync)

    suspend fun getGenres(search: String = "") = libraryDatabase.genreDao().getAll(search).map(::Genre)
    fun getGenresAsync(search: String = "") = libraryDatabase.genreDao().getAllAsync(search).map(::GenreAsync)
    fun getGenresAsync(sort: Sort, order: Order, search: String = "") = libraryDatabase.genreDao().getAllAsyncSorted(sort, order, search).map(::GenreAsync)

    suspend fun getTrackGenres(track: Track) = libraryDatabase.genreDao().getFromTrack(track.path).map(::Genre).toSet()
    fun getTrackGenresAsync(track: Track) = libraryDatabase.genreDao().getFromTrackAsync(track.path).map(::GenreAsync).map{it.toSet()}

    suspend fun getTracksByGenre(genre: Genre) = libraryDatabase.trackDao().getByGenre(genre.name).map(::Track)
    fun getTracksByGenreAsync(genre: Genre) = libraryDatabase.trackDao().getByGenreAsync(genre.name).map(::TrackAsync)

    suspend fun getDirectories(search: String = "") = libraryDatabase.directoryDao().getAll(search).map(::Directory)
    fun getDirectoriesAsync(search: String = "") = libraryDatabase.directoryDao().getAllAsync(search).map(::DirectoryAsync)
    fun getDirectoriesAsync(sort: Sort, order: Order, search: String = "") = libraryDatabase.directoryDao().getAllAsyncSorted(sort, order, search).map(::DirectoryAsync)
    suspend fun getTracksByDirectory(directory: Directory) = libraryDatabase.trackDao().getByDirectory(directory.directory).map(::Track)
    fun getTracksByDirectoryAsync(directory: Directory) = libraryDatabase.trackDao().getByDirectoryAsync(directory.directory).map(::TrackAsync)


    suspend fun insertPlaylist(playlist: Playlist): Long {
        return libraryDatabase.playlistDao().insertPlaylist(playlist.toPlaylistEntity())
    }

    suspend fun updatePlaylist(playlist: Playlist) {
        if (playlist.id == null) return
        libraryDatabase.playlistDao().updatePlaylist(playlist.toPlaylistEntity())
    }

    suspend fun getPlaylists(search: String = "") = libraryDatabase.playlistDao().getAll(search).map(::Playlist)

    suspend fun getPlaylistsWithDeleted() = libraryDatabase.playlistDao().getAllAndDeleted().map(::Playlist)

    suspend fun getPlaylist(id: Long?): Playlist? = id?.let{ libraryDatabase.playlistDao().get(it) }?.let(::Playlist)
    suspend fun getPlaylistTracks(playlist: Playlist) = playlist.id?.let{libraryDatabase.playlistDao().getPlaylistTracks(it).map(::Track)} ?: listOf()

    suspend fun flushDeletedPlaylists() {
        libraryDatabase.playlistDao().flushDeletedPlaylists()
    }

    suspend fun deletePlaylist(playlist: Playlist) {
        if (playlist.id == null) return
        libraryDatabase.playlistDao().deletePlaylist(playlist.toPlaylistEntity())
    }

    suspend fun fillPlaylist(playlist: Playlist) {
        val id = playlist.id
        val tracks = playlist.tracks
        if (id == null || tracks == null) return
        libraryDatabase.playlistDao().replacePlaylistItems(id, tracks.mapIndexed { index, track -> PlaylistItem(id, track.path, index.toShort()) })
    }

    suspend fun addFavorite(item: Favoritable) {
        if (item.favoriteRef.isBlank()) return
        libraryDatabase.favoriteDao().insert(
            FavoriteEntity(ref = item.favoriteRef, type = item.favoriteType.dbValue)
        )
    }

    suspend fun removeFavorite(item: Favoritable) {
        if (item.favoriteRef.isBlank()) return
        libraryDatabase.favoriteDao().delete(item.favoriteType.dbValue, item.favoriteRef)
    }

    suspend fun toggleFavorite(item: Favoritable): Boolean {
        if (item.favoriteRef.isBlank()) return false
        return libraryDatabase.favoriteDao().toggle(item.favoriteType.dbValue, item.favoriteRef)
    }

    suspend fun isFavorite(item: Favoritable): Boolean {
        if (item.favoriteRef.isBlank()) return false
        return libraryDatabase.favoriteDao().isFavorite(item.favoriteType.dbValue, item.favoriteRef)
    }

    fun isFavoriteAsync(item: Favoritable): Flow<Boolean> {
        if (item.favoriteRef.isBlank()) return flowOf(false)
        return libraryDatabase.favoriteDao().isFavoriteAsync(item.favoriteType.dbValue, item.favoriteRef)
    }

    private suspend fun resolveFavorite(entity: FavoriteEntity): Favoritable? {
        return when (FavoriteType.fromDbValue(entity.type)) {
            FavoriteType.TRACK -> getTrack(entity.ref)
            FavoriteType.ALBUM -> Album.decodeFavoriteRef(entity.ref)?.let { (name, artist) ->
                libraryDatabase.albumDao().getOrNull(name, artist)?.let(::Album)
            }
            FavoriteType.ARTIST -> Artist(entity.ref)
            FavoriteType.GENRE -> Genre(entity.ref)
            FavoriteType.PLAYLIST -> entity.ref.toLongOrNull()?.let { id ->
                libraryDatabase.playlistDao().getExisting(id)?.let(::Playlist)
            }
            FavoriteType.DIRECTORY -> Directory(Directory.decodeFavoriteRef(entity.ref))
            null -> null
        }
    }

    suspend fun getFavorites(): List<Favoritable> {
        return libraryDatabase.favoriteDao().getAll().mapNotNull { resolveFavorite(it) }
    }

    fun getFavoritesAsync(): Flow<List<Favoritable>> {
        return libraryDatabase.favoriteDao().getAllAsync().map { list ->
            list.mapNotNull { resolveFavorite(it) }
        }
    }

    suspend fun getFavoritesByType(type: FavoriteType): List<Favoritable> {
        return libraryDatabase.favoriteDao().getByType(type.dbValue).mapNotNull { resolveFavorite(it) }
    }

    fun getFavoritesByTypeAsync(type: FavoriteType): Flow<List<Favoritable>> {
        return libraryDatabase.favoriteDao().getByTypeAsync(type.dbValue).map { list ->
            list.mapNotNull { resolveFavorite(it) }
        }
    }

}