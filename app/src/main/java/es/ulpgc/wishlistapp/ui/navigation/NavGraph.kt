package es.ulpgc.wishlistapp.ui.navigation

import android.net.Uri
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import androidx.compose.runtime.remember
import com.google.firebase.auth.FirebaseAuth
import es.ulpgc.wishlistapp.domain.repository.AuthRepository
import es.ulpgc.wishlistapp.ui.screens.friends.FriendsScreen
import es.ulpgc.wishlistapp.ui.screens.friends.FriendsViewModel
import es.ulpgc.wishlistapp.ui.screens.home.HomeScreen
import es.ulpgc.wishlistapp.ui.screens.home.HomeViewModel
import es.ulpgc.wishlistapp.ui.screens.login.LoginScreen
import es.ulpgc.wishlistapp.ui.screens.login.LoginViewModel
import es.ulpgc.wishlistapp.ui.screens.profile.friend.FriendProfileScreen
import es.ulpgc.wishlistapp.ui.screens.profile.friend.FriendProfileViewModel
import es.ulpgc.wishlistapp.ui.screens.profile.own.ProfileScreen
import es.ulpgc.wishlistapp.ui.screens.profile.own.ProfileViewModel
import es.ulpgc.wishlistapp.ui.screens.register.RegisterScreen
import es.ulpgc.wishlistapp.ui.screens.register.RegisterViewModel
import es.ulpgc.wishlistapp.ui.screens.wishlistdetail.friend.FriendWishListDetailScreen
import es.ulpgc.wishlistapp.ui.screens.wishlistdetail.friend.FriendWishListDetailViewModel
import es.ulpgc.wishlistapp.ui.screens.wishlistdetail.own.WishListDetailScreen
import es.ulpgc.wishlistapp.ui.screens.wishlistdetail.own.WishListDetailViewModel
import es.ulpgc.wishlistapp.ui.screens.wishlists.WishListsScreen
import es.ulpgc.wishlistapp.ui.screens.wishlists.WishListsViewModel
import org.koin.androidx.compose.koinViewModel
import org.koin.compose.koinInject

sealed class Screen(val route: String) {
    data object Register : Screen("register")
    data object Home : Screen("home/{userName}") {
        fun createRoute(userName: String) = "home/$userName"
    }
    data object SignIn : Screen("sign_in")
    data object MyLists : Screen("my_lists")
    data object Friends : Screen("friends")
    data object Profile : Screen("profile")
    data object FriendProfile : Screen("friend_profile/{friendUid}") {
        fun createRoute(friendUid: String) = "friend_profile/${Uri.encode(friendUid)}"
    }
    data object WishListDetail : Screen("wishlist_detail/{listId}") {
        fun createRoute(listId: String) = "wishlist_detail/${Uri.encode(listId)}"
    }
    data object FriendWishListDetail : Screen("friend_wishlist_detail/{friendUid}/{listId}") {
        fun createRoute(friendUid: String, listId: String) =
            "friend_wishlist_detail/${Uri.encode(friendUid)}/${Uri.encode(listId)}"
    }
}

@Composable
fun NavGraph(
    navController: NavHostController = rememberNavController(),
    authRepository: AuthRepository = koinInject(),
    startDestination: String = remember(authRepository) {
        if (authRepository.currentUserId != null) {
            val firebaseUser = FirebaseAuth.getInstance().currentUser
            val userName = firebaseUser?.displayName?.takeIf { it.isNotBlank() } ?: "Usuario"
            Screen.Home.createRoute(userName)
        } else {
            Screen.SignIn.route
        }
    }
) {
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val mainRoutes = setOf(
        Screen.Home.route,
        Screen.MyLists.route,
        Screen.Friends.route,
        Screen.Profile.route,
        Screen.FriendProfile.route,
        Screen.WishListDetail.route,
        Screen.FriendWishListDetail.route
    )

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            if (currentRoute in mainRoutes) {
                BottomNavigationMenu(
                    selectedRoute = when (currentRoute) {
                        Screen.FriendProfile.route, Screen.FriendWishListDetail.route -> Screen.Friends.route
                        Screen.WishListDetail.route -> Screen.MyLists.route
                        else -> currentRoute
                    },
                    onDestinationSelected = { route ->
                        if (route != currentRoute) {
                            val destinationRoute = if (route == Screen.Home.route) {
                                val homeEntry = runCatching { navController.getBackStackEntry(Screen.Home.route) }.getOrNull()
                                val userName = homeEntry?.arguments?.getString("userName")
                                    ?: FirebaseAuth.getInstance().currentUser?.displayName?.takeIf { it.isNotBlank() }
                                    ?: "Usuario"
                                Screen.Home.createRoute(userName)
                            } else {
                                route
                            }

                            navController.navigate(destinationRoute) {
                                popUpTo(Screen.Home.route)
                                launchSingleTop = true
                            }
                        }
                    }
                )
            }
        }
    ) { contentPadding ->
        NavHost(
            navController = navController,
            startDestination = startDestination,
            modifier = Modifier
                .fillMaxSize()
                .padding(contentPadding)
        ) {
            composable(Screen.SignIn.route) {
                val loginViewModel: LoginViewModel = koinViewModel()

                LoginScreen(
                    viewModel = loginViewModel,
                    onNavigateToRegister = {
                        navController.navigate(Screen.Register.route)
                    },
                    onLoginSuccess = { userName ->
                        navController.navigate(Screen.Home.createRoute(userName)) {
                            popUpTo(Screen.SignIn.route) { inclusive = true }
                        }
                    }
                )
            }

            composable(Screen.Register.route) {
                val registerViewModel: RegisterViewModel = koinViewModel()

                RegisterScreen(
                    viewModel = registerViewModel,
                    onNavigateToSignIn = {
                        navController.navigate(Screen.SignIn.route)
                    },
                    onRegisterSuccess = { userName ->
                        navController.navigate(Screen.Home.createRoute(userName)) {
                            popUpTo(Screen.Register.route) { inclusive = true }
                        }
                    }
                )
            }

            composable(
                route = Screen.Home.route,
                arguments = listOf(navArgument("userName") { type = NavType.StringType })
            ) { homeBackStackEntry ->
                val userName = homeBackStackEntry.arguments?.getString("userName") ?: "Usuario"
                val homeViewModel: HomeViewModel = koinViewModel()
                HomeScreen(
                    userName = userName,
                    viewModel = homeViewModel,
                    onWishListsClick = {
                        navController.navigate(Screen.MyLists.route) {
                            launchSingleTop = true
                        }
                    },
                    onFriendsClick = {
                        navController.navigate(Screen.Friends.route) {
                            launchSingleTop = true
                        }
                    },
                    onBirthdayClick = { friendUid ->
                        navController.navigate(Screen.FriendProfile.createRoute(friendUid))
                    },
                    onEventClick = { listId ->
                        navController.navigate(Screen.WishListDetail.createRoute(listId))
                    }
                )
            }

            composable(Screen.MyLists.route) {
                val wishListsViewModel: WishListsViewModel = koinViewModel()
                WishListsScreen(
                    viewModel = wishListsViewModel,
                    onWishListClick = { listId ->
                        navController.navigate(Screen.WishListDetail.createRoute(listId))
                    }
                )
            }

            composable(
                route = Screen.WishListDetail.route,
                arguments = listOf(navArgument("listId") { type = NavType.StringType })
            ) { backStackEntry ->
                val listId = requireNotNull(backStackEntry.arguments?.getString("listId"))
                val wishListDetailViewModel: WishListDetailViewModel = koinViewModel()
                WishListDetailScreen(
                    listId = listId,
                    viewModel = wishListDetailViewModel,
                    onBackClick = { navController.popBackStack() }
                )
            }

            composable(Screen.Friends.route) {
                val friendsViewModel: FriendsViewModel = koinViewModel()
                FriendsScreen(
                    viewModel = friendsViewModel,
                    onFriendClick = { friendUid ->
                        navController.navigate(Screen.FriendProfile.createRoute(friendUid))
                    }
                )
            }

            composable(Screen.Profile.route) {
                val profileViewModel: ProfileViewModel = koinViewModel()
                ProfileScreen(
                    viewModel = profileViewModel,
                    onSignOut = {
                        authRepository.signOut()
                        navController.navigate(Screen.SignIn.route) {
                            popUpTo(0) { inclusive = true }
                        }
                    }
                )
            }

            composable(
                route = Screen.FriendProfile.route,
                arguments = listOf(navArgument("friendUid") { type = NavType.StringType })
            ) { friendProfileEntry ->
                val friendUid = requireNotNull(
                    friendProfileEntry.arguments?.getString("friendUid")
                )
                val friendProfileViewModel: FriendProfileViewModel = koinViewModel()
                FriendProfileScreen(
                    friendUid = friendUid,
                    viewModel = friendProfileViewModel,
                    onWishListClick = { targetFriendUid, listId ->
                        navController.navigate(
                            Screen.FriendWishListDetail.createRoute(targetFriendUid, listId)
                        )
                    }
                )
            }

            composable(
                route = Screen.FriendWishListDetail.route,
                arguments = listOf(
                    navArgument("friendUid") { type = NavType.StringType },
                    navArgument("listId") { type = NavType.StringType }
                )
            ) { backStackEntry ->
                val friendUid = requireNotNull(backStackEntry.arguments?.getString("friendUid"))
                val listId = requireNotNull(backStackEntry.arguments?.getString("listId"))
                val friendWishListDetailViewModel: FriendWishListDetailViewModel = koinViewModel()
                FriendWishListDetailScreen(
                    friendUid = friendUid,
                    listId = listId,
                    viewModel = friendWishListDetailViewModel,
                    onBackClick = { navController.popBackStack() }
                )
            }
        }
    }
}
