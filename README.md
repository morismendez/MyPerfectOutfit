# 🧥 MyPerfectOutfit

<p align="center">
  <img src="app/src/main/mipmap-hdpi/ic_launcher.png" alt="MyPerfectOutfit Logo" width="120" height="120"/>
</p>

<p align="center">
  <b>Tu Asistente de Estilo Personal e Inteligente para Android</b>
</p>

<p align="center">
  <img src="https://img.shields.io/badge/Platform-Android-3DDC84?style=flat-square&logo=android&logoColor=white" alt="Platform">
  <img src="https://img.shields.io/badge/Language-Kotlin-7F52FF?style=flat-square&logo=kotlin&logoColor=white" alt="Language">
  <img src="https://img.shields.io/badge/UI-Jetpack%20Compose-4285F4?style=flat-square&logo=jetpackcompose&logoColor=white" alt="Jetpack Compose">
  <img src="https://img.shields.io/badge/DI-Hilt-00599C?style=flat-square&logo=dagger&logoColor=white" alt="Hilt">
  <img src="https://img.shields.io/badge/Database-Room-000000?style=flat-square&logo=sqlite&logoColor=white" alt="Room">
  <img src="https://img.shields.io/badge/AI-Azure%20AI-0089D6?style=flat-square&logo=microsoftazure&logoColor=white" alt="Azure AI">
  <img src="https://img.shields.io/badge/License-MIT-yellow.svg?style=flat-square" alt="License">
</p>

---

## 🎯 Objetivo del Proyecto

**MyPerfectOutfit** es una aplicación móvil avanzada desarrollada nativamente para Android que revoluciona la gestión del guardarropa personal y la planificación de vestimenta diaria y de viajes. Utilizando inteligencia artificial de vanguardia (**Azure AI**) y una arquitectura moderna orientada a componentes, la app ayuda a los usuarios a organizar su ropa, crear combinaciones perfectas según la ocasión y el clima, planificar maletas para viajes y recibir asesoramiento de moda personalizado en tiempo real.

---

## ✨ Funcionalidades Principales

1. 👗 **Armario Virtual Completo**:
   - Gestión detallada de prendas categorizadas (camisas, pantalones, chaquetas, vestidos, zapatos, corbatas, bolsos, accesorios, etc.).
   - Filtros avanzados, búsqueda y control de estados (uso, favoritos, notas).
2. 🤖 **Asesor de Estilo con Inteligencia Artificial (AI Style Chat)**:
   - Chat interactivo integrado con servicios de Azure AI para consultas de moda, recomendaciones de atuendos y resolución de dudas estilísticas.
3. 🗓️ **Planificador de Outfits**:
   - Calendario semanal y diario para planificar qué ponerse con antelación, evitando repeticiones y adaptándose a eventos específicos.
4. 🇾 **Gestión Inteligente de Maletas (Suitcase & Travel)**:
   - Creación de listas de equipaje optimizadas para viajes según el destino, duración y clima.
   - Asistente de revisión post-viaje y notificaciones mediante `WorkManager`.
5. ⚡ **Importación Masiva y Análisis por Lotes (Batch Import)**:
   - Carga rápida y procesamiento fotográfico por lotes respaldado por análisis visual (`ML Kit Image Labeling` y workers en segundo plano).
6. 🧺 **Control de Lavado (Laundry Tracker)**:
   - Seguimiento automático o manual de prendas limpias, en uso o pendientes de lavado.
7. ☁️ **Respaldo y Sincronización**:
   - Integración con **Google Drive API** y copias de seguridad locales/remotas para asegurar que nunca pierdas tu inventario de ropa.

---

## 🏛️ Arquitectura del Software

El proyecto sigue estrictamente los principios de **Clean Architecture** y el patrón **MVVM (Model-View-ViewModel)**, garantizando una separación clara de responsabilidades, alta testabilidad y escalabilidad:

```
com.myperfectoutfit/
├── data/
│   ├── local/        # Base de datos Room (Entities, DAOs, Converters, Backup)
│   ├── remote/       # Servicios Retrofit y clientes de Azure AI / Google Drive
│   └── repository/   # Implementaciones de repositorios de datos
├── di/               # Módulos de Inyección de Dependencias (Dagger Hilt)
├── domain/           # Modelos de dominio y lógica de negocio
├── ui/               # Pantallas (Compose), Componentes reutilizables, ViewModels y Navegación
├── util/             # Utilidades, gestores de caché y notificaciones
└── worker/           # Trabajos en segundo plano con WorkManager
```

---

## 🧰 Tecnologías y Stack Tecnológico

- **Desarrollo UI**: [Jetpack Compose](https://developer.android.com/jetpack/compose) & [Material 3](https://m3.material.io/) para una interfaz moderna, fluida y adaptativa.
- **Inyección de Dependencias**: [Hilt (Dagger)](https://dagger.dev/hilt/) para la gestión de dependencias en todo el ciclo de vida de la app.
- **Persistencia de Datos**: [Room Database](https://developer.android.com/training/data-storage/room) con soporte KSP para almacenamiento local robusto y consultas eficientes.
- **Conectividad y Red**: [Retrofit](https://square.github.io/retrofit/) y [OkHttp](https://square.github.io/okhttp/) para la comunicación con APIs REST y Azure AI.
- **Asincronía**: Kotlin Coroutines y `StateFlow` / `SharedFlow` para flujos reactivos no bloqueantes.
- **Carga de Imágenes**: [Coil](https://coil-kt.github.io/coil/) para la carga eficiente y asincrónica de imágenes locales y remotas.
- **Procesamiento en Segundo Plano**: [WorkManager](https://developer.android.com/topic/libraries/architecture/workmanager) para sincronización, análisis por lotes y alertas de viajes.
- **Seguridad**: [Security Crypto](https://developer.android.com/topic/security/data) (`EncryptedSharedPreferences`) para el almacenamiento seguro de credenciales y tokens.
- **Servicios Cloud & IA**:
  - **Azure AI Services**: Modelos generativos y de consulta para recomendaciones de estilismo.
  - **Firebase** (Config, Analytics, AppCheck) y **Google Drive API** para respaldos y analítica.
  - **Google ML Kit** para clasificación preliminar de imágenes y visión artificial.

---

## 📄 Licencia

Este proyecto está bajo los términos de la licencia **MIT**. Consulta el archivo [LICENSE](LICENSE) para más detalles.
