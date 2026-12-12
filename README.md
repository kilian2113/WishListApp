# WishListApp · Listas de deseos compartidas

![Kotlin](https://img.shields.io/badge/Kotlin-7F52FF?style=flat-square&logo=kotlin&logoColor=white)
![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-4285F4?style=flat-square&logo=jetpackcompose&logoColor=white)
![Android](https://img.shields.io/badge/Android-3DDC84?style=flat-square&logo=android&logoColor=white)
![Firebase](https://img.shields.io/badge/Firebase-Auth%20%26%20Firestore-FFCA28?style=flat-square&logo=firebase&logoColor=black)
![Cloudinary](https://img.shields.io/badge/Cloudinary-Im%C3%A1genes-3448C5?style=flat-square&logo=cloudinary&logoColor=white)
![Koin](https://img.shields.io/badge/Koin-DI-F58220?style=flat-square)

---

WishListApp es una aplicación Android nativa para crear y compartir listas de deseos asociadas a eventos (cumpleaños, celebraciones, Navidad…) con un círculo de amigos. Cada usuario gestiona sus propias listas de regalos y consulta las de sus amigos, que pueden reservar un regalo para que no se compre dos veces. El propietario de la lista no ve las reservas, de modo que se mantiene la sorpresa.

---

## Índice

1. [Descripción y objetivos](#descripción-y-objetivos)
2. [Funcionalidades](#funcionalidades)
3. [Capturas de pantalla](#capturas-de-pantalla)
4. [Tecnologías](#tecnologías)
5. [Arquitectura](#arquitectura)
   - [Estructura del proyecto](#estructura-del-proyecto)
   - [Modelo de datos](#modelo-de-datos)
6. [Configuración y ejecución](#configuración-y-ejecución)
   - [Requisitos](#requisitos)
   - [Firebase](#firebase)
   - [Cloudinary](#cloudinary)
   - [Compilación y ejecución](#compilación-y-ejecución)
7. [Pruebas](#pruebas)
8. [Librerías, recursos y licencias](#librerías-recursos-y-licencias)
9. [Uso de IA generativa](#uso-de-ia-generativa)

---

## Descripción y objetivos

Elegir un regalo suele implicar preguntar a terceros, coordinarse por mensajería o arriesgarse a que dos personas regalen lo mismo. WishListApp reúne en un solo lugar lo que cada persona desea (con precio, prioridad, enlace e imagen), las fechas relevantes (cumpleaños de los amigos y fechas de los eventos) y la coordinación entre amigos mediante reservas.

La aplicación está dirigida a usuarios de Android que quieren organizar regalos con amigos y familiares. No requiere conocimientos técnicos: basta con registrarse y añadir amigos mediante su código personal.

**Objetivos principales:**

- Permitir crear, editar y eliminar listas de deseos y sus regalos.
- Compartir las listas con los amigos, con control de visibilidad.
- Reservar regalos de las listas de los amigos sin que el propietario lo vea.
- Mostrar los próximos cumpleaños y eventos en la pantalla de inicio.
- Aplicar una arquitectura MVVM con separación de capas, programación asíncrona con corrutinas y tratamiento de errores y estados de carga.

---

## Funcionalidades

| Módulo | Funcionalidades |
|---|---|
| **Autenticación** | Registro con nombre, nombre de usuario único, correo, fecha de nacimiento, contraseña y aceptación de los términos de uso. Inicio de sesión con correo y contraseña. **Persistencia de la sesión** en el dispositivo (auto-login al abrir la app) y opción de cerrar sesión desde el menú del perfil. |
| **Inicio** | Número de amigos y de listas, cumpleaños de los amigos en los próximos 30 días y próximos eventos de las listas propias (máximo 10). |
| **Mis listas** | Crear, editar y eliminar listas con nombre, descripción y fecha del evento. Visibilidad para todos los amigos o solo para amigos seleccionados. |
| **Regalos** | Añadir, editar y eliminar regalos con nombre, precio, prioridad (alta, media o baja), descripción, enlace al producto e imagen subida desde la galería. |
| **Amigos** | Código personal de 8 caracteres que se puede regenerar. Añadir amigos por código, buscarlos, eliminarlos y consultar su perfil y sus listas visibles. |
| **Perfil** | Avatar, nombre, nombre de usuario, descripción, aficiones y tallas de camiseta, pantalón y calzado. |
| **Reservas** | Reservar y cancelar regalos en las listas de los amigos, con el estado (disponible, reservado por mí, reservado por otro) actualizado en tiempo real. |
| **Errores** | Mensajes en español para los errores habituales (sin conexión, credenciales incorrectas, código de amigo inexistente, regalo ya reservado…). Las escrituras sin conexión fallan con un aviso en lugar de quedarse bloqueadas. |

### Fuera del alcance de esta versión

- Versión para iOS.
- Inicio de sesión con proveedores externos (Google, etc.).
- Notificaciones de cumpleaños y eventos próximos, y aviso cuando el propietario de una lista elimina un regalo que se había reservado.
- Hacer la foto del regalo con la cámara desde la propia aplicación (actualmente se elige desde la galería).
- Funcionamiento completo sin conexión.
- Una pantalla que reúna todos los regalos que ha reservado el usuario.

---

## Capturas de pantalla

<!-- Sustituir por las capturas reales, guardadas en docs/capturas/ -->

<div align="center">

| Registro | Inicio de sesión | Inicio | Mis listas |
|---|---|---|---|
| <img width="160" height="366" alt="registro" src="https://github.com/user-attachments/assets/2d0d1fd0-1fa6-4f7e-bd5f-11303314ab51" /> | <img width="160" height="366" alt="iniciarSesion" src="https://github.com/user-attachments/assets/43282675-229e-40bb-8d7e-20ba00bdcc58" /> | <img width="160" height="366" alt="inicio" src="https://github.com/user-attachments/assets/1c6b9ac8-4fb5-4383-9350-62748057b359" /> | <img width="160" height="366" alt="misListas" src="https://github.com/user-attachments/assets/be67f30c-f192-4c8e-9aa4-3c1386084aee" /> |

| Detalle de lista | Añadir regalo | Amigos | Perfil de amigo |
|---|---|---|---|
| <img width="160" height="366" alt="detalleLista" src="https://github.com/user-attachments/assets/24fb533b-b18d-4d05-881e-29f151df0aaa" /> | <img width="160" height="366" alt="añadirRegalo" src="https://github.com/user-attachments/assets/a823bbf1-0385-4536-89eb-8cb19f561d22" /> | <img width="160" height="366" alt="amigos" src="https://github.com/user-attachments/assets/2c8beb1f-a634-4f93-8921-4ddf77f70848" /> | <img width="160" height="366" alt="perfilAmigo" src="https://github.com/user-attachments/assets/73ae9ed6-aacd-4797-9edd-3488b0ee195b" /> |

| Lista de un amigo | Detalle de regalo | Perfil | Editar Perfil |
|---|---|---|---|
| <img width="160" height="366" alt="listaAmigo" src="https://github.com/user-attachments/assets/368ea77c-79a2-4520-b195-74850a1d32ed" /> | <img width="160" height="366" alt="detalleRegalo" src="https://github.com/user-attachments/assets/06265baf-01f6-4a09-bcd8-3333b050ab36" /> | <img width="160" height="366" alt="perfil" src="https://github.com/user-attachments/assets/03163d1a-c66d-42b0-8c7e-5fb6f6086395" /> | <img width="160" height="366" alt="editarPerfil" src="https://github.com/user-attachments/assets/503b2c88-7b5d-4b14-982e-8d9ffb67c959" /> |

</div>

---

## Tecnologías

| Herramienta | Versión |
|---|---|
| Kotlin | 2.0.21 |
| Android Gradle Plugin | 9.5.1 |
| Gradle (wrapper) | 9.6.0 |
| JDK (ejecución de Gradle) | 25 |
| Jetpack Compose (BOM) | 2024.10.01 · Material 3 |
| Navigation Compose | 2.8.3 |
| Lifecycle ViewModel Compose | 2.8.7 |
| Koin (inyección de dependencias) | 4.0.0 |
| Firebase (BOM) · Authentication y Cloud Firestore | 33.5.1 |
| Coil (carga de imágenes) | 2.7.0 |
| OkHttp (subida de imágenes a Cloudinary) | 4.12.0 |
| MockK (framework de pruebas unitarias) | 1.13.13 |
| Kotlin Coroutines | 1.9.0 |
| SDK de Android | `compileSdk 37` · `targetSdk 35` · `minSdk 24` (Android 7.0) |

---

## Arquitectura

La aplicación sigue el patrón **MVVM (Model-View-ViewModel)** con el patrón **Repositorio** e **inyección de dependencias con Koin**. El código se organiza en tres capas:

- **`ui/`**: la **Vista** (pantallas y componentes de Jetpack Compose) y los **ViewModels**. Cada pantalla tiene un `ViewModel` que expone su estado como `StateFlow` y recibe las acciones del usuario como eventos.
- **`domain/`**: los modelos, las interfaces de los repositorios, las reglas de validación (`policy/`) y las excepciones propias de la aplicación. No depende de Firebase.
- **`data/`**: las implementaciones de los repositorios, las únicas clases que se comunican con Firebase y Cloudinary. Traducen los documentos de Firestore a modelos y los errores de Firebase a excepciones del dominio.

Las operaciones de red se ejecutan con **corrutinas** en `viewModelScope`, sin bloquear la interfaz. Las consultas puntuales devuelven `Result<T>` y los datos en tiempo real (las reservas) se exponen como `Flow`. Los errores se convierten en excepciones del dominio en la capa de datos y en mensajes en español en la capa de interfaz (`ErrorMessageMapper`).

### Estructura del proyecto

```
app/src/main/java/es/ulpgc/wishlistapp/
├── MainActivity.kt         # Punto de entrada de la interfaz
├── WishlistApp.kt          # Clase Application: arranca Koin
├── di/                     # Módulo de Koin (AppModule)
├── domain/
│   ├── model/              # WishList, Gift, Friend, UserProfile…
│   ├── repository/         # Interfaces de los repositorios
│   ├── policy/             # Reglas de validación (usuario, código de amigo, URL)
│   └── error/              # Excepciones propias (AppException y derivadas)
├── data/
│   ├── repository/         # Implementaciones con Firebase y Cloudinary
│   ├── mapper/             # Documentos de Firestore → modelos; errores de Firebase → dominio
│   ├── firebase/           # Utilidades de corrutinas y tiempos de espera para Firebase
│   └── service/            # Comprobación de conexión y registro de nombres de usuario
└── ui/
    ├── screens/            # Una carpeta por pantalla: Screen, ViewModel, State y Event
    ├── components/         # Componentes reutilizables
    ├── navigation/         # NavGraph y menú inferior
    ├── error/              # ErrorMessageMapper
    └── theme/              # Tema de Material 3

app/src/test/java/es/ulpgc/wishlistapp/
├── data/                   # Tests de repositorios (Auth, Friends, Profile, WishList, Reservation, Cloudinary) y mappers
├── domain/                 # Tests de políticas de dominio (Username, FriendCode, Url)
├── ui/                     # Tests de ViewModels de todas las pantallas y ErrorMessageMapper
└── util/                   # Reglas de corrutinas (MainDispatcherRule) y mocks de Firebase Tasks (TaskMocks)
```

### Modelo de datos

Los datos se almacenan en **Cloud Firestore** y las imágenes de los regalos en **Cloudinary** (en Firestore solo se guarda su URL).

| Colección | Contenido |
|---|---|
| `users/{uid}` | Perfil: nombre, nombre de usuario, correo, fecha de nacimiento, código de amigo, descripción, aficiones, avatar y tallas. |
| `users/{uid}/friends/{friendUid}` | Amigos añadidos por el usuario. |
| `users/{uid}/wishlists/{listId}` | Listas: nombre, descripción, fecha del evento, visibilidad, amigos permitidos y número de regalos. |
| `users/{uid}/wishlists/{listId}/gifts/{giftId}` | Regalos: nombre, precio, prioridad, descripción, enlace e imagen. |
| `reservations/{giftId}` | Reserva de un regalo: lista, propietario y usuario que reserva. |
| `usernames/{username}` | Garantiza que cada nombre de usuario es único. |
| `friendCodes/{code}` | Relaciona cada código de amigo con su usuario. |

---

## Configuración y ejecución

### Requisitos

- **Android Studio** en una versión reciente compatible con Android Gradle Plugin 9.5.1.
- **JDK 25** para ejecutar Gradle. El proyecto lo indica en `gradle/gradle-daemon-jvm.properties`; si no está instalado, Gradle intenta descargarlo. También puede instalarse manualmente (por ejemplo, [Eclipse Temurin 25](https://adoptium.net/)).
- **Android SDK Platform 37** (se instala desde el SDK Manager de Android Studio).
- Un **emulador o dispositivo** con Android 7.0 (API 24) o superior y **conexión a Internet**. Las pruebas se realizaron en un emulador *Medium Phone* con API 37.
- Una cuenta de **Firebase** y otra de **Cloudinary** (ambas tienen planes gratuitos).

### Firebase

El fichero `google-services.json` **no se incluye en el repositorio**. Para ejecutar la aplicación con un proyecto propio:

1. Crear un proyecto en la [consola de Firebase](https://console.firebase.google.com/).
2. Añadir una aplicación Android con el nombre de paquete **`es.ulpgc.wishlistapp`**.
3. Descargar `google-services.json` y copiarlo en la carpeta **`app/`**.
4. En **Authentication**, activar el proveedor **Correo electrónico/contraseña**.
5. En **Firestore Database**, crear la base de datos y publicar las reglas de seguridad siguientes.

<details>
<summary><b>Reglas de seguridad de Firestore</b></summary>

```
rules_version = '2';

service cloud.firestore {
  match /databases/{database}/documents {

    function signedIn() {
      return request.auth != null;
    }

    function isFriendOf(ownerUid) {
      return exists(/databases/$(database)/documents/users/$(request.auth.uid)/friends/$(ownerUid));
    }

    match /users/{userId} {
      allow get: if request.auth != null
        && (
          request.auth.uid == userId
          || exists(
            /databases/$(database)/documents/users/$(request.auth.uid)/friends/$(userId)
          )
        );
      allow list: if false;
      allow create: if request.auth != null
        && request.auth.uid == userId
        && request.resource.data.username.matches('^[A-Za-z0-9_]{3,20}$')
        && getAfter(
          /databases/$(database)/documents/usernames/$(request.resource.data.username)
        ).data.uid == request.auth.uid;

      allow delete: if request.auth != null && request.auth.uid == userId;

      allow update: if request.auth != null
        && request.auth.uid == userId
        && (
          request.resource.data.username == resource.data.username
          || getAfter(
            /databases/$(database)/documents/usernames/$(request.resource.data.username)
          ).data.uid == request.auth.uid
        );

      match /friends/{friendUid} {
        allow get, list: if request.auth != null && request.auth.uid == userId;

        allow create: if request.auth != null
          && request.auth.uid == userId
          && friendUid != userId
          && request.resource.data.keys().hasOnly(['uid', 'addedAt'])
          && request.resource.data.keys().hasAll(['uid', 'addedAt'])
          && request.resource.data.uid == friendUid
          && request.resource.data.addedAt == request.time
          && exists(
            /databases/$(database)/documents/users/$(friendUid)
          );

        allow update: if false;
        allow delete: if request.auth != null && request.auth.uid == userId;
      }

      match /wishlists/{listId} {
        allow read: if signedIn() && (request.auth.uid == userId || isFriendOf(userId));
        allow create, update, delete: if signedIn() && request.auth.uid == userId;

        match /gifts/{giftId} {
          allow read: if signedIn() && (request.auth.uid == userId || isFriendOf(userId));
          allow create, update, delete: if signedIn() && request.auth.uid == userId;
        }
      }
    }

    match /usernames/{username} {
      allow get: if request.auth != null;
      allow list: if false;

      allow create: if request.auth != null
        && username.matches('^[A-Za-z0-9_]{3,20}$')
        && request.resource.data.keys().hasOnly(['uid'])
        && request.resource.data.uid == request.auth.uid
        && getAfter(
          /databases/$(database)/documents/users/$(request.auth.uid)
        ).data.username == username;

      allow update: if false;

      allow delete: if request.auth != null
        && resource.data.uid == request.auth.uid
        && getAfter(
          /databases/$(database)/documents/users/$(request.auth.uid)
        ).data.username != username;
    }

    match /friendCodes/{code} {
      allow get: if request.auth != null;
      allow list: if false;

      allow create: if request.auth != null
        && request.resource.data.keys().hasOnly(['uid'])
        && request.resource.data.uid == request.auth.uid
        && code.matches('^[A-HJ-NP-Z2-9]{8}$')
        && getAfter(
          /databases/$(database)/documents/users/$(request.auth.uid)
        ).data.friendCode == code;

      allow update: if false;

      allow delete: if request.auth != null
        && resource.data.uid == request.auth.uid
        && getAfter(
          /databases/$(database)/documents/users/$(request.auth.uid)
        ).data.friendCode != code;
    }

    match /reservations/{giftId} {
      allow read: if signedIn();
      allow create: if signedIn()
        && request.resource.data.giftId == giftId
        && request.resource.data.reserverUid == request.auth.uid
        && request.resource.data.ownerUid != request.auth.uid
        && isFriendOf(request.resource.data.ownerUid);
      allow update: if false;
      allow delete: if signedIn()
        && (resource.data.reserverUid == request.auth.uid
            || resource.data.ownerUid == request.auth.uid);
    }
  }
}
```

</details>

### Cloudinary

Las imágenes de los regalos se suben a Cloudinary mediante un *upload preset* sin firmar, por lo que la aplicación no necesita ninguna clave privada.

1. Crear una cuenta en [Cloudinary](https://cloudinary.com/) y anotar el **Cloud name** del panel principal.
2. En **Settings → Upload → Upload presets**, crear un preset con **Signing mode: Unsigned**.
3. Añadir ambos valores al fichero **`local.properties`** de la raíz del proyecto (este fichero no se sube al repositorio):

```properties
sdk.dir=C\:\\Users\\<usuario>\\AppData\\Local\\Android\\Sdk
CLOUDINARY_CLOUD_NAME=<tu_cloud_name>
CLOUDINARY_UPLOAD_PRESET=<tu_upload_preset>
```

Gradle lee estos valores y los expone en `BuildConfig`.

### Compilación y ejecución

1. Clonar el repositorio:
   ```bash
   git clone https://github.com/kilian2113/WishListApp.git
   ```
2. Abrir la carpeta del proyecto en Android Studio y esperar a que termine la sincronización de Gradle.
3. Añadir `app/google-services.json` y configurar `local.properties` como se indica arriba.
4. Seleccionar un emulador o dispositivo y pulsar **▶**.

También puede generarse el APK de depuración desde la terminal:

```bash
./gradlew assembleDebug        # Windows: .\gradlew.bat assembleDebug
```

El APK queda en `app/build/outputs/apk/debug/app-debug.apk`.

---

## Pruebas

El proyecto cuenta con una cobertura completa de **tests unitarios** (JUnit 4, MockK y `kotlinx-coroutines-test`) en `app/src/test/`, que cubren:

- **La capa de datos completa**: todos los repositorios de Firebase y Cloudinary (`AuthRepositoryImpl`, `FriendRepositoryImpl`, `ProfileRepositoryImpl`, `WishListRepositoryImpl`, `ReservationRepositoryImpl` y `CloudinaryImageRepository`), simulando operaciones asíncronas de Firebase Tasks y transacciones de Firestore mediante utilidades creadas a medida (`TaskMocks.kt`).
- Los **ViewModels** de todas las pantallas: carga, validaciones, estados de carga y errores (por ejemplo, sin conexión o regalo ya reservado), sustituyendo los repositorios por dobles de prueba con MockK.
- Las **reglas del dominio y políticas**: validación de nombre de usuario (`UsernamePolicy`), código de amigo (`FriendCodePolicy`) y URLs (`UrlPolicy`).
- El **tratamiento de errores** (`ErrorMessageMapper`) y los **mapeadores de datos** (`FirestoreMapper` y `FirebaseExceptionMapper`).

Para ejecutarlos:

```bash
./gradlew testDebugUnitTest    # Windows: .\gradlew.bat testDebugUnitTest
```

El informe se genera en `app/build/reports/tests/testDebugUnitTest/index.html`.

**Integración continua:** el workflow [`.github/workflows/android-test.yml`](./.github/workflows/android-test.yml) compila la aplicación y ejecuta los tests en GitHub Actions en cada *push* a `main`, `develop` y `test/**`, y en cada *pull request* a `main` y `develop`. Necesita el secreto de repositorio `GOOGLE_SERVICES_JSON` con el contenido de `google-services.json`. El informe de tests se guarda como artefacto de cada ejecución.

Las pruebas manuales de los flujos completos con Firebase (registro, amigos, listas, reservas y situaciones sin conexión) están documentadas en la memoria del proyecto.

---

## Librerías, recursos y licencias

| Librería o recurso | Uso | Licencia |
|---|---|---|
| Kotlin, Kotlin Coroutines | Lenguaje y programación asíncrona | Apache 2.0 |
| AndroidX, Jetpack Compose, Material 3, Navigation | Interfaz y navegación | Apache 2.0 |
| Material Icons Extended | Iconos de la interfaz | Apache 2.0 |
| Firebase Authentication y Cloud Firestore | Autenticación y base de datos | Apache 2.0 (SDK) |
| Koin | Inyección de dependencias | Apache 2.0 |
| Coil | Carga de imágenes | Apache 2.0 |
| OkHttp | Peticiones HTTP a Cloudinary | Apache 2.0 |
| JUnit 4 | Tests unitarios | EPL 1.0 |
| MockK | Dobles de prueba en los tests | Apache 2.0 |
| Cloudinary | Almacenamiento de imágenes (servicio externo, plan gratuito) | Términos de Cloudinary |

---

## Uso de IA generativa

Durante el desarrollo se utilizó **GitHub Copilot (modo agente en Visual Studio Code)** y **Gemini en Android Studio**: apoyo en el desarrollo de funcionalidades, la refactorización de la arquitectura, el tratamiento de errores y la escritura de tests unitarios. Ambos agentes trabajaron con las reglas del fichero `AGENT.md`, que les obligan a proponer cada cambio y esperar la aprobación del equipo antes de aplicarlo.


---

<div align="center">

**Trabajo final · Programación de Aplicaciones Móviles Nativas**

*Universidad de Las Palmas de Gran Canaria · 2026/2027*

</div>

<table align="center">
  <tr>
    <td align="center">
      <a href="https://github.com/AliciaM05">
        <img src="https://github.com/AliciaM05.png" width="100px;" alt="Alicia María Rodríguez Trujillo"/>
        <br />
        <sub><b>Alicia María Rodríguez Trujillo</b></sub>
      </a>
    </td>
    <td align="center">
      <a href="https://github.com/kilian2113">
        <img src="https://github.com/kilian2113.png" width="100px;" alt="Kilian Santana Delgado"/>
        <br />
        <sub><b>Kilian Santana Delgado</b></sub>
      </a>
    </td>
  </tr>
</table>
