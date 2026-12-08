package es.ulpgc.wishlistapp.di

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import es.ulpgc.wishlistapp.data.repository.AuthRepositoryImpl
import es.ulpgc.wishlistapp.data.repository.CloudinaryImageRepository
import es.ulpgc.wishlistapp.data.repository.FriendRepositoryImpl
import es.ulpgc.wishlistapp.data.repository.ProfileRepositoryImpl
import es.ulpgc.wishlistapp.data.repository.ReservationRepositoryImpl
import es.ulpgc.wishlistapp.data.repository.WishListRepositoryImpl
import es.ulpgc.wishlistapp.data.service.NetworkConnectivityChecker
import es.ulpgc.wishlistapp.domain.repository.AuthRepository
import es.ulpgc.wishlistapp.domain.repository.FriendRepository
import es.ulpgc.wishlistapp.domain.repository.ImageRepository
import es.ulpgc.wishlistapp.domain.repository.ProfileRepository
import es.ulpgc.wishlistapp.domain.repository.ReservationRepository
import es.ulpgc.wishlistapp.domain.repository.WishListRepository
import es.ulpgc.wishlistapp.ui.screens.friends.FriendsViewModel
import es.ulpgc.wishlistapp.ui.screens.home.HomeViewModel
import es.ulpgc.wishlistapp.ui.screens.login.LoginViewModel
import es.ulpgc.wishlistapp.ui.screens.profile.friend.FriendProfileViewModel
import es.ulpgc.wishlistapp.ui.screens.profile.own.ProfileViewModel
import es.ulpgc.wishlistapp.ui.screens.register.RegisterViewModel
import es.ulpgc.wishlistapp.ui.screens.wishlistdetail.friend.FriendWishListDetailViewModel
import es.ulpgc.wishlistapp.ui.screens.wishlistdetail.own.WishListDetailViewModel
import es.ulpgc.wishlistapp.ui.screens.wishlists.WishListsViewModel
import okhttp3.OkHttpClient
import org.koin.android.ext.koin.androidContext
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

val appModule = module {
    single { FirebaseAuth.getInstance() }
    single { FirebaseFirestore.getInstance() }
    single { OkHttpClient() }
    single { NetworkConnectivityChecker(androidContext()) }
    single<ImageRepository> { CloudinaryImageRepository(androidContext(), get()) }
    single<AuthRepository> { AuthRepositoryImpl(get(), get()) }
    single<FriendRepository> { FriendRepositoryImpl(get(), get(), get()) }
    single<ProfileRepository> { ProfileRepositoryImpl(get(), get()) }
    single<WishListRepository> { WishListRepositoryImpl(get(), get(), get()) }
    single<ReservationRepository> { ReservationRepositoryImpl(get(), get()) }
    viewModel { RegisterViewModel(get()) }
    viewModel { LoginViewModel(get()) }
    viewModel { FriendsViewModel(get()) }
    viewModel { HomeViewModel(get(), get()) }
    viewModel { FriendProfileViewModel(get(), get()) }
    viewModel { FriendWishListDetailViewModel(get(), get(), get()) }
    viewModel { ProfileViewModel(get()) }
    viewModel { WishListsViewModel(get(), get()) }
    viewModel { WishListDetailViewModel(get(), get(), get()) }
}
