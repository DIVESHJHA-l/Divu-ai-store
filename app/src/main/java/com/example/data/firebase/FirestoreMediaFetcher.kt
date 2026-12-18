package com.example.data.firebase

import android.content.Context
import android.net.Uri
import coil.ImageLoader
import coil.decode.DataSource
import coil.decode.ImageSource
import coil.fetch.FetchResult
import coil.fetch.Fetcher
import coil.fetch.SourceResult
import coil.request.Options
import com.example.R
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await
import okio.Buffer

/**
 * Resolves `firestore-media://<mediaId>` URIs stored in Cloud Firestore `/app_media/{mediaId}`
 * so app icons, screenshots, and user avatars render transparently through Coil when Firebase
 * Storage is uninitialized.
 */
class FirestoreMediaFetcher(
    private val mediaId: String,
    private val db: FirebaseFirestore,
    private val options: Options
) : Fetcher {

    override suspend fun fetch(): FetchResult? {
        if (mediaId.isBlank()) return null
        val snap = db.collection("app_media").document(mediaId).get().await()
        val blob = snap.getBlob("data") ?: return null
        val contentType = snap.getString("contentType") ?: "image/jpeg"
        val buffer = Buffer().write(blob.toBytes())
        return SourceResult(
            source = ImageSource(source = buffer, context = options.context),
            mimeType = contentType,
            dataSource = DataSource.NETWORK
        )
    }

    class Factory(private val context: Context) : Fetcher.Factory<Uri> {
        private val db: FirebaseFirestore by lazy {
            FirebaseFirestore.getInstance(
                context.applicationContext.getString(R.string.firestore_database_id)
            )
        }

        override fun create(data: Uri, options: Options, imageLoader: ImageLoader): Fetcher? {
            if (data.scheme != "firestore-media") return null
            val mediaId = (data.host ?: data.path?.trimStart('/')).orEmpty().trim()
            if (mediaId.isBlank()) return null
            return FirestoreMediaFetcher(mediaId = mediaId, db = db, options = options)
        }
    }
}
