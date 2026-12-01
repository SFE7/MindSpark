package com.mindspark.compose

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStore
import com.mindspark.compose.core.auth.AuthGateway
import com.mindspark.compose.core.auth.AuthService
import com.mindspark.compose.core.auth.DataStoreTokenStore
import com.mindspark.compose.core.auth.KeystoreTokenCipher
import com.mindspark.compose.core.auth.LoginLauncher
import com.mindspark.compose.core.auth.OkHttpAuthGateway
import com.mindspark.compose.core.auth.TokenStore
import com.mindspark.compose.core.config.EnvConfig
import com.mindspark.compose.core.network.OkHttpWsConnector
import com.mindspark.compose.core.network.UserApi
import com.mindspark.compose.core.network.WsConnector
import com.mindspark.compose.core.network.WsService
import com.mindspark.compose.core.network.buildLongTimeoutClient
import com.mindspark.compose.core.network.buildOkHttp
import com.mindspark.compose.core.network.buildRetrofit
import com.mindspark.compose.features.notifications.data.NetworkNotificationRepository
import com.mindspark.compose.features.notifications.data.NotificationApi
import com.mindspark.compose.features.notifications.data.NotificationRepository
import com.mindspark.compose.features.rooms.data.NetworkRoomRepository
import com.mindspark.compose.features.rooms.data.RoomApi
import com.mindspark.compose.features.rooms.data.RoomRepository
import com.mindspark.compose.features.whiteboard.data.CategoryApi
import com.mindspark.compose.features.whiteboard.data.CategoryRepository
import com.mindspark.compose.features.whiteboard.data.CommentApi
import com.mindspark.compose.features.whiteboard.data.CommentRepository
import com.mindspark.compose.features.whiteboard.data.DrawingApi
import com.mindspark.compose.features.whiteboard.data.DrawingRepository
import com.mindspark.compose.features.whiteboard.data.IdeaApi
import com.mindspark.compose.features.whiteboard.data.IdeaRepository
import com.mindspark.compose.features.whiteboard.data.NetworkCategoryRepository
import com.mindspark.compose.features.whiteboard.data.NetworkCommentRepository
import com.mindspark.compose.features.whiteboard.data.NetworkDrawingRepository
import com.mindspark.compose.features.whiteboard.data.NetworkIdeaRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import java.util.concurrent.TimeUnit

private val Context.authDataStore: DataStore<Preferences> by preferencesDataStore("mindspark_auth")
private val Context.pendingCheckoutDataStore: DataStore<Preferences> by preferencesDataStore("mindspark_pending_checkout")
private val Context.whiteboardPrefsDataStore: DataStore<Preferences> by preferencesDataStore("mindspark_whiteboard_prefs")

class AppContainer(context: Context) {
    val env: EnvConfig = EnvConfig(BuildConfig.HOST_IP)
    val appScope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    val tokenStore: TokenStore = DataStoreTokenStore(context.authDataStore, KeystoreTokenCipher(), appScope)
    val authGateway: AuthGateway = OkHttpAuthGateway(env, OkHttpClient())
    val authService: AuthService = AuthService(authGateway, tokenStore)
    val okHttp: OkHttpClient = buildOkHttp(authService)
    val retrofit: Retrofit = buildRetrofit(env, okHttp)
    val retrofitAi: Retrofit = buildRetrofit(env, buildLongTimeoutClient(okHttp, 70))
    val retrofitMedia: Retrofit = buildRetrofit(
        env,
        buildLongTimeoutClient(okHttp, 40)
            .newBuilder()
            .writeTimeout(40, TimeUnit.SECONDS)
            .build()
    )
    val userApi: UserApi = retrofit.create(UserApi::class.java)
    val roomApi: RoomApi = retrofit.create(RoomApi::class.java)
    val roomRepository: RoomRepository = NetworkRoomRepository(roomApi)
    val ideaApi: IdeaApi = retrofit.create(IdeaApi::class.java)
    val ideaRepository: IdeaRepository = NetworkIdeaRepository(ideaApi)
    val categoryApi: CategoryApi = retrofit.create(CategoryApi::class.java)
    val categoryRepository: CategoryRepository = NetworkCategoryRepository(categoryApi)
    val commentApi: CommentApi = retrofit.create(CommentApi::class.java)
    val commentRepository: CommentRepository = NetworkCommentRepository(commentApi)
    val drawingApi: DrawingApi = retrofit.create(DrawingApi::class.java)
    val drawingRepository: DrawingRepository = NetworkDrawingRepository(drawingApi)
    val votePoolApi: com.mindspark.compose.features.votepool.data.VotePoolApi =
        retrofit.create(com.mindspark.compose.features.votepool.data.VotePoolApi::class.java)
    val votePoolRepository: com.mindspark.compose.features.votepool.data.VotePoolRepository =
        com.mindspark.compose.features.votepool.data.NetworkVotePoolRepository(votePoolApi)
    val notificationApi: NotificationApi = retrofit.create(NotificationApi::class.java)
    val notificationRepository: NotificationRepository = NetworkNotificationRepository(notificationApi)
    val sessionApi: com.mindspark.compose.features.sessions.data.SessionApi =
        retrofitMedia.create(com.mindspark.compose.features.sessions.data.SessionApi::class.java)
    val sessionRepository: com.mindspark.compose.features.sessions.data.SessionRepository =
        com.mindspark.compose.features.sessions.data.SessionRepository(sessionApi)
    val exportSaver: com.mindspark.compose.core.share.ExportSaver =
        com.mindspark.compose.core.share.ExportSaver(context)
    val billingApi: com.mindspark.compose.features.billing.data.BillingApi =
        retrofit.create(com.mindspark.compose.features.billing.data.BillingApi::class.java)
    val billingRepository: com.mindspark.compose.features.billing.data.BillingRepository =
        com.mindspark.compose.features.billing.data.BillingRepository(billingApi, env)
    val pendingCheckoutStore: com.mindspark.compose.features.billing.data.PendingCheckoutStore =
        com.mindspark.compose.features.billing.data.DataStorePendingCheckoutStore(context.pendingCheckoutDataStore, appScope)
    val whiteboardPrefsStore: com.mindspark.compose.features.whiteboard.data.WhiteboardPrefsStore =
        com.mindspark.compose.features.whiteboard.data.DataStoreWhiteboardPrefsStore(context.whiteboardPrefsDataStore)
    val mediaApi: com.mindspark.compose.features.media.data.MediaApi =
        retrofitMedia.create(com.mindspark.compose.features.media.data.MediaApi::class.java)
    val roomMediaApi: com.mindspark.compose.features.media.data.RoomMediaApi =
        retrofit.create(com.mindspark.compose.features.media.data.RoomMediaApi::class.java)
    val mediaRepository: com.mindspark.compose.features.media.data.MediaRepository =
        com.mindspark.compose.features.media.data.MediaRepository(mediaApi, roomMediaApi)
    val imageCache: com.mindspark.compose.features.media.data.ImageCache =
        com.mindspark.compose.features.media.data.ImageCache()
    val imagePreparer: com.mindspark.compose.features.media.data.ImagePreparer =
        com.mindspark.compose.features.media.data.AndroidImagePreparer(context)
    val aiApi: com.mindspark.compose.features.ai.data.AiApi =
        retrofitAi.create(com.mindspark.compose.features.ai.data.AiApi::class.java)
    val aiRepository: com.mindspark.compose.features.ai.data.AiRepository =
        com.mindspark.compose.features.ai.data.NetworkAiRepository(aiApi)
    val wsConnector: WsConnector = OkHttpWsConnector(okHttp)
    val wsService: WsService = WsService(env, authService, wsConnector, appScope)
    val loginLauncher: LoginLauncher = LoginLauncher(env, context)
}
