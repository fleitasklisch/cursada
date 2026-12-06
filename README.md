# Cursada

App para Android que te ayuda a organizar tu carrera universitaria: plan de estudios con correlativas, notas, promedio, asistencia (con cuántas veces más podés faltar), vencimiento de la regularidad, horarios, fechas de parciales, entregas y finales, recordatorios, widgets y notificaciones puntuales.

Carreras disponibles:

| Universidad | Carrera | Plan |
|---|---|---|
| Universidad Nacional Arturo Jauretche (UNAJ) | Licenciatura en Economía | Res. CS N° 101/19 |
| Universidad Nacional de Quilmes (UNQ) | Tecnicatura Universitaria en Ciencias Empresariales (TUCE) | Res. CS N° 272/11 |
| Universidad Nacional de Quilmes (UNQ) | Licenciatura en Administración | Res. CS N° 274/11 |

La TUCE y la Licenciatura en Administración se pueden **acoplar**: comparten materias, así que lo que aprobás cuenta para las dos (ver [Carreras que se acoplan](#carreras-que-se-acoplan)).

> **App no oficial.** La armó un alumno para organizarse mejor con la cursada. No la hizo ni la respalda ninguna universidad. Para fechas, inscripciones y trámites, chequeá siempre la info oficial de la universidad.

- **Funciona sin internet:** no tiene cuenta ni servidor. La única conexión es para consultar si hay una versión nueva en los releases de GitHub, y se puede apagar.
- **Descarga:** [cursada.apk](https://github.com/fleitasklisch/cursada-economia/releases/latest/download/cursada.apk) baja directo la última versión. El APK de cada versión está en [Releases](https://github.com/fleitasklisch/cursada-economia/releases).
- **Tus datos quedan en tu teléfono** (SQLite interno). Solo salen si vos exportás un backup.

---

## Índice

1. [Qué hace](#qué-hace)
2. [Widgets](#widgets)
3. [Notificaciones](#notificaciones)
4. [Datos, privacidad y backup](#datos-privacidad-y-backup)
5. [Estructura del repositorio](#estructura-del-repositorio)
6. [Stack técnico](#stack-técnico)
7. [Compilar e instalar](#compilar-e-instalar)
8. [Releases y actualizaciones](#releases-y-actualizaciones)
9. [El plan de estudios (backend)](#el-plan-de-estudios-backend)
10. [Base de datos](#base-de-datos)
11. [Cómo funcionan algunas cosas por dentro](#cómo-funcionan-algunas-cosas-por-dentro)
12. [Problemas conocidos y consejos](#problemas-conocidos-y-consejos)

---

## Qué hace

### Primer ingreso
- **Universidad › carrera › acople:** elegís tu universidad (con buscador por nombre o sigla), tu carrera y, si se puede, la carrera que se le acopla. Desde el paso 2 la app ya se pinta con los colores de la universidad.
- Después pide tu nombre y tu año de ingreso, junto con el aviso de que no es oficial.
- Todo eso se puede cambiar después en **Ajustes**: tocás el círculo con tus iniciales, arriba a la derecha.
- Los que ya usaban la app cuando había una sola carrera siguen en la Licenciatura en Economía, sin pasar por el alta.

### Carreras que se acoplan
La TUCE (UNQ) es el tramo inicial de la Licenciatura en Administración: sus 12 obligatorias son el Ciclo básico de la licenciatura y, según la Res. CD 042/14, si elegís como electivas Contabilidad II, Costos I, Economía III y Administración II, cubren el Nivel I.

- **Una nota, dos carreras:** cada materia tiene un código único en la universidad (`unq-contab2`). Si las dos carreras lo usan, la nota se carga una vez y cuenta para las dos.
- **Tarjeta de «Mi carrera»:** es la misma de siempre, con dos botones abajo: «Técnico 9 de 16» y «Licenciatura 9 de 31». El elegido cambia el título, la barra, el promedio y el plan de estudios.
- **Plan de estudios:** las pestañas son los bloques de cada plan (Obligatorias y Electivas; o Ciclo básico, Nivel I, Nivel II, Electivas y Orientadas). Un aviso verde dice qué materias de la pestaña cuentan también para la otra carrera, y en las electivas de la TUCE se marcan las 4 que conviene elegir.
- **Requisitos por bloque:** en la Licenciatura, para cursar el Nivel I hace falta el 50 % del Ciclo básico aprobado; para el Nivel II, el 100 % del Ciclo básico y el 50 % del Nivel I; para electivas y orientadas, el 100 % de los dos. Las materias que todavía no se pueden cursar dicen cuántos finales faltan.
- **Estadísticas:** la TUCE aparece como título intermedio y la Licenciatura como título de grado.
- **Festejos:** terminar la TUCE es el festejo de título intermedio; terminar la Licenciatura, el de carrera.
- Se suma o se quita desde **Ajustes › Tu carrera**. Quitarla no borra notas.

### Mi carrera
- **Tarjeta azul:** muestra el avance (materias aprobadas sobre el total y su %), tu promedio, cuántas materias estás cursando y la **meta de promedio**.
  - Tocando la tarjeta abrís **Estadísticas**.
  - Tocando el cuadradito de la meta la editás.
- **Calculadora inversa de la meta:** si ponés con qué promedio te querés recibir, te dice qué promedio necesitás en las materias que te faltan. Por ejemplo, «7,5 · Necesitás para tu 8».
  - Siempre redondea para arriba.
  - Si la meta ya no se puede alcanzar, muestra «+10».
  - Si te alcanza con aprobar, muestra la nota mínima.
- **Próxima fecha importante:** prioriza los finales.
- **Cursando ahora:** las materias en curso con su horario y modalidad.
- **Plan de estudios:** las materias por año (1.º a 5.º), más Optativas y Extracurriculares. Al abrir la app se muestra el primer año que todavía tiene materias sin aprobar.
  - Cada materia muestra su número, su estado y, si está bloqueada, qué correlativas te faltan, por número («Correlativas: 2 y 4»).

### Festejos
Cuando marcás una materia como **Aprobada** y cerrás su ficha, la app festeja con confeti hecho de las formas del logo: cuadraditos, puntos, anillos «C» y tiras, en los colores de la app. Hay tres niveles:

| Nivel | Cuándo | Qué pasa |
|---|---|---|
| Materia | Aprobás cualquier materia | Una ráfaga desde abajo, un cartel «¡Aprobaste!» con la materia y la nota, y una vibración corta. No interrumpe. |
| Título intermedio | Aprobás la última de las materias 1 a 21 | Cañones desde las dos esquinas, lluvia de confeti, un cartel «¡Ya sos Analista Económico/a!» y una vibración más larga. |
| Carrera | Aprobás la última materia del plan | Cañones, fuegos artificiales con dorado, lluvia que sigue mientras el cartel está abierto, «¡Te recibiste!» con tu nombre y tu promedio final, y la vibración más larga. |

Para verlos sin aprobar nada, solo en builds de depuración:
```bash
adb shell am start -n io.github.fleitasklisch.cursada.dev/io.github.fleitasklisch.cursada.MainActivity --es destino festejo-materia   # o festejo-intermedio / festejo-carrera
```

### Estadísticas
Se abren tocando la tarjeta azul. Para volver usás «‹ Mi carrera» o el botón atrás.

- **Arriba:** porcentaje del plan aprobado, promedio actual y año estimado de egreso.
  - El egreso se calcula con tu ritmo de materias por año desde el año de ingreso.
- **Plan por año:** una barra por año, partida por estado: aprobadas, final pendiente, cursando y por cursar.
- **Título intermedio y título de grado:** dos tarjetas con lo que te falta para *Analista Económico/a* (materias 1 a 21) y para *Licenciado/a en Economía* (todo el plan).
  - Cuando completás las materias aparece el botón **«Ya lo tramité»**. Al tocarlo, la tarjeta cambia a un fondo oscuro con una escarapela con el isologo (celeste para el intermedio, dorada para el de grado), el título y tu nombre.
  - Con **«Aún no lo tramité»** vuelve a la versión anterior.
- **Tu meta de promedio:**
  - El detalle de la calculadora, con un reparto concreto («13 con 7 y 12 con 8»).
  - Una franja con el promedio mínimo y el máximo que todavía podés alcanzar.
- **Tus notas finales:** cada nota y la línea del promedio acumulado, con la meta punteada. Si tocás un punto, ves la materia.
- **Cómo te fue:** cuántas materias tenés con cada nota.
- **Asistencia este cuatrimestre:** una barra por materia en curso, con una raya en el mínimo (75 %) y la etiqueta «Bien», «Justa» o «En riesgo».

### Asignaturas
- **En curso:** una tarjeta por materia con comisión, profesor/a, horario, % de asistencia con las faltas que te quedan («Te queda 1 falta»), parciales y la próxima fecha con cuenta regresiva.
- **Aprobadas:** incluye las regulares con final pendiente. En esas se ve cuándo vence la regularidad (en ámbar si faltan menos de 90 días, en rojo si ya venció).
- **Pendientes:** primero las que ya podés cursar, después las bloqueadas, con lo que les falta.
- **Aviso de inscripción:** cuántas materias podés anotarte según tus correlativas.

### Ficha de una materia
Se abre tocando cualquier materia.

- **Correlativas:** con su número, cada una marcada como «Pendiente» o ✓.
- **Estado:** Por cursar, Cursando, Regular o Aprobada.
- **Nota final:** cuando la materia está Aprobada. Tiene que estar entre 4 y 10; no deja cargar una nota fuera de rango.
- **Cuando está Cursando:**
  - **Comisión y Profesor/a:** se ven como texto. Al tocarlos se vuelven un campo editable.
  - **Cuatro cuadros, una sección por vez:** Parciales, Horarios, Notas y Asistencia. Cada cuadro muestra un resumen (la próxima fecha, los días de cursada, las últimas notas, el porcentaje y las faltas que quedan) y al tocarlo abre solo esa sección. «‹» o el botón atrás vuelven a los cuadros.
  - **Parciales, entregas y finales:** las fechas de esa materia con cuenta regresiva («En 3 días»). «+ Agregar» abre el formulario con la materia ya elegida.
  - **Horarios:** día, hora de inicio y fin, y modalidad **Presencial** (con aula) o **Virtual** (sin aula ni plataforma).
  - **Notas de parciales, recuperatorios y TPs:** de 1 a 10. Los parciales se numeran en el orden en que los cargás.
    - **Recuperatorios:** al cargar uno elegís qué parcial recupera (se propone el de nota más baja). Su nota reemplaza a la del parcial en el cuadro de Notas, en la tarjeta de la materia y en el promedio, y el parcial se ve como «~~3~~ → 7».
    - Cada parcial admite un recuperatorio. Quitar un parcial quita también su recuperatorio.
  - **Asistencia:**
    - Elegís las fechas de inicio y fin de la cursada. La app recorre tus horarios y cuenta cada clase como **presente**, así que solo marcás las excepciones.
    - Las **clases que ya pasaron** se cambian tocándolas: Presente → Ausente → Sin clase.
    - Las **próximas clases** solo pueden quedar *Pendiente* o *Sin clase*, por ejemplo un feriado o un paro. Si una queda en «Sin clase», ese día no te llega la notificación.
    - Si no cargaste fecha de fin, se muestran las próximas 4 semanas.
    - **Cuántas veces más podés faltar:** con la fecha de fin cargada, la app cuenta todas las clases de la cursada (menos las «sin clase») y te dice cuántas faltas te quedan antes de quedar libre. Verde si te sobran, ámbar si quedan 1 o 2, rojo si no podés faltar más.
- **Guardado:** las fechas, la asistencia, los horarios y las notas se guardan apenas los cargás. Al cerrar la ficha se guardan el estado, la comisión y el profesor sobre lo que ya está en la base, así que nunca se pisan las fechas de cursada.
- **Cuando está Regular:**
  - **Quedaste regular el:** al pasar a Regular se propone el fin de la cursada (o hoy) y se puede cambiar.
  - **Vencimiento:** la regularidad dura 4 cuatrimestres. La app muestra la fecha y cuánto falta, y avisa 90, 30 y 7 días antes y el mismo día.
  - **Finales desaprobados:** un contador con − / +. Con 3 desaprobados hay que recursar; con 2 te avisa que te queda un intento.
  - **Fechas de final:** igual que los parciales de una materia en curso.

### Calendario
- **Una sola vista para todo:** parciales, entregas/TPs, finales, trámites, recordatorios, vencimientos de regularidad y, opcionalmente, clases.
- **Filtros:** los chips de colores filtran y también sirven de leyenda. Las clases están apagadas por defecto.
- **Grilla del mes:** cada día tiene puntos de colores según lo que hay. Tocando un día ves la agenda desde ese día.
- **Formulario único:** sirve para crear un parcial, entrega/TP, final, trámite o recordatorio.
  - La hora se guarda redondeada al minuto, sin segundos.
  - Los recordatorios se tildan como hechos desde la agenda.

### Ajustes
- **Perfil:** nombre, año de ingreso y promedio con el que te querés recibir.
- **Tu carrera:** cambiarla (vuelve al alta) y sumar o quitar la que se acopla.
- **Apariencia:**
  - **Colores de la app:** «Por defecto» (azul Cursada), «Según mi universidad» (bordó en la UNQ, azul en la UNAJ) u «Otra universidad». Cambian la app, los widgets y las notificaciones.
  - **Ícono en la pantalla de inicio:** Claro, Lleno u Oscuro, con el color del tema o siempre azul. Se cambia al cerrar Ajustes.
- **Widgets:** elegís cuáles agregar a la pantalla de inicio o tocás «Agregar todos». Android pide confirmar cada uno.
- **Backup:** guardar una copia o restaurarla (ver [más abajo](#datos-privacidad-y-backup)).
- **Notificaciones puntuales:** accesos directos a los permisos que hacen falta para que los avisos lleguen a horario.
- **Acerca de:** el aviso de app no oficial.

### Pantalla de inicio e ícono
- **Logo propio «Cursada»:** un cuadradito oscuro, una «C» que funciona como anillo de progreso y un punto arriba, más el texto «Cursada». Es el mismo en todas las carreras y universidades: no usa el logo ni el nombre de ninguna.
  - Está diseñado en FigCraft (página «Logo propio»). Arriba a la izquierda de cada pantalla se dibuja en Compose (`Isologo` en `ui/Carreras.kt`) para que la «C» tome el color del tema; `res/drawable/logo_cursada.xml` (logo completo) e `isologo_cursada.xml` (solo el símbolo) son los vectores del splash y los widgets.
- **Al abrir la app:** pantalla blanca con el logo completo (Android 12+ SplashScreen API, vía `core-splashscreen`).
- **Ícono:** seis variantes (Claro, Lleno y Oscuro, en azul y en bordó), adaptativas y con versión monocromática para los íconos temáticos. Cada una es un `activity-alias` del manifiesto y se habilita una sola a la vez. La notificación usa el mismo símbolo en blanco.
  - Al pasar de una versión anterior, Android puede quitar el ícono de la pantalla de inicio porque cambió el componente que lo abre: se vuelve a agregar desde el cajón de apps.

---

## Widgets

Están hechos con Jetpack Glance. Los widgets de Android no reconocen el deslizamiento lateral, así que para avanzar se toca (o se usan las flechas); las listas sí se pueden deslizar hacia arriba y abajo. Cada widget recuerda su propia vista, aunque tengas dos iguales. Se agregan desde **Ajustes › Widgets** o con el método habitual: mantener apretado el fondo de pantalla › Widgets › Cursada.

| Widget | Qué muestra | Interacción |
|---|---|---|
| **Hoy** | Agenda de los próximos 7 días agrupada por día («Hoy», «Mañana», «Jueves 3»): clases (con aula o «Virtual»), parciales, entregas, finales, trámites y recordatorios. | Scroll vertical para ver todo. Tocar abre el Calendario. |
| **Próxima clase** | La próxima clase, cuándo empieza y dónde. Desde 15 minutos antes de una clase de hoy (y hasta medianoche) pregunta «¿Fuiste a …?». | **Fui / Falté** marca la asistencia sin abrir la app. Tocar recorre las próximas 5 clases («Después · Mié 15:00»). |
| **Próxima evaluación** | Un parcial, entrega o final con los días que faltan, en el color de su tipo (azul, violeta o ámbar). | **‹ ›** recorre todas las fechas que vienen; los puntitos marcan cuál estás viendo. |
| **Avance** | Tres vistas: anillo con el % de la carrera; promedio; y meta, con el promedio que necesitás en las materias que faltan para llegar a la que fijaste. | Tocar pasa a la vista siguiente. |
| **Asistencia** | Porcentaje de una materia en curso y cuántas veces más podés faltar. Empieza por la más comprometida. | Tocar pasa a la siguiente materia. |
| **Recordatorio** | Todos los recordatorios pendientes. | Scroll vertical; el círculo los marca como hechos y **+** crea uno nuevo. |

- Se actualizan cada vez que cambiás algo en la app.
- También se actualizan periódicamente, en el mantenimiento de cada 3 h y en el refresco de medianoche.

---

## Notificaciones

| Aviso | Cuándo | Acciones |
|---|---|---|
| Parcial, entrega o final | 3 días, 24 h y 1 h antes | Al tocarla abre el calendario |
| Trámite | 24 h y 1 h antes | Al tocarla abre el calendario |
| Recordatorio | A la hora exacta | **Hecho** / **Posponer 10 min** |
| Clase | 15 min antes del inicio | **Presente** / **Ausente** |
| Faltas al límite | Cuando te queda 1 falta, cuando no podés faltar más y cuando te pasaste (una vez por cada cambio). Si la materia no tiene fecha de fin, avisa una vez por día si quedó debajo del 75 % | Al tocarla abre la app |
| Regularidad por vencer | 90, 30 y 7 días antes, y el día que vence, a las 10:00 | Al tocarla abre el calendario |

- **Si no respondés la notificación de clase,** se vuelve a enviar cada 15 minutos hasta que termina la clase.
- **No te llega la notificación de clase** si ya la marcaste, si marcaste «Sin clase» ese día o si la fecha está fuera de la cursada.
- **Si te quedan 2 faltas o menos,** la notificación de clase lo dice («Podés faltar 1 vez más»).
- **Diseño:** las notificaciones usan un diseño propio con los colores de la app: una caja con la fecha, título, detalle y hora.
- **Después de reiniciar o actualizar:** las alarmas se reprograman solas al reiniciar el teléfono, al actualizar la app y al cambiar la hora o la zona horaria.

### Permisos que usa

| Permiso | Para qué |
|---|---|
| `POST_NOTIFICATIONS` | Mostrar avisos (Android 13+). |
| `USE_EXACT_ALARM` / `SCHEDULE_EXACT_ALARM` | Programar alarmas exactas. |
| `RECEIVE_BOOT_COMPLETED` | Reprogramar las alarmas al reiniciar el teléfono. |
| `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` | Pedir que el sistema no frene la app. |
| `VIBRATE` | Vibración de los festejos. |
| `INTERNET` | Solo para consultar los releases de GitHub (versiones nuevas). |

---

## Datos, privacidad y backup

- **Dónde se guardan:** todos los datos personales están en una base SQLite interna de la app (`unaj.db`): perfil, estados de materias, notas, horarios, asistencia, fechas y recordatorios. La carrera elegida, el acople y la apariencia van en las preferencias de la app (`cursada.xml`), porque hacen falta antes de dibujar la primera pantalla. Ninguna otra app tiene acceso.
- **Conexión:** lo único que sale del teléfono es un pedido a la API pública de GitHub para ver el último release. No se envía ningún dato tuyo, y el aviso automático se apaga en Ajustes › Actualizaciones.
- **Qué pasa si la desinstalás:** se borran los datos. Hacé un backup antes.

### Backup (Ajustes › Backup)

- **Guardar copia:**
  - Crea el archivo `unaj-backup-AAAA-MM-DD.json` con todos tus datos.
  - Elegís dónde guardarlo: Drive, Descargas, etc.
- **Restaurar:**
  - Abrís un backup y, después de una confirmación, **reemplaza todos los datos actuales**.
  - Si el archivo no es un backup de esta app, no se toca nada.
  - Al terminar se reprograman las alarmas.
- **Formato:** es JSON legible (`formato: 1`).
  - Tiene las listas `perfil`, `cursadas`, `horarios`, `notas`, `eventos`, `recordatorios` y `asistencias`, y `seleccion` (carrera, acople y apariencia).
  - Lee también los backups de cuando la app se llamaba «UNAJ Economía»; como no traen `seleccion`, se queda la carrera actual.
  - Las versiones nuevas de la app pueden leer backups viejos: los campos nuevos tienen valores por defecto.

---

## Estructura del repositorio

```
unaj-app/
├── backend/                      # Datos estáticos (se empaquetan como assets)
│   ├── universidades.json        # Universidades, sus carreras y su tema de colores
│   └── carreras/                 # Un plan de estudios por carrera
│       ├── unaj-economia.json
│       ├── unq-tuce.json
│       └── unq-administracion.json
└── frontend/                     # Proyecto Android (Gradle)
    ├── build.gradle.kts
    ├── settings.gradle.kts
    ├── gradle/libs.versions.toml # Versiones de dependencias
    └── app/
        ├── build.gradle.kts
        └── src/main/
            ├── AndroidManifest.xml
            ├── kotlin/io/github/fleitasklisch/cursada/
            │   ├── MainActivity.kt       # UnajApp (Application) + Activity, splash, pin de widgets
            │   ├── data/
            │   │   ├── plan/Plan.kt      # Modelo y carga de universidades y planes
            │   │   ├── Seleccion.kt      # Carrera, acople, colores e ícono elegidos
            │   │   ├── db/Db.kt          # Room: entidades, DAO, migraciones, Backup
            │   │   └── Repo.kt           # Une plan + datos; asistencia calculada; meta de promedio
            │   ├── notif/Alarmas.kt      # AlarmManager, notificaciones, receivers, WorkManager
            │   ├── widget/
            │   │   ├── Widgets.kt        # Los 6 widgets Glance
            │   │   └── PinWidgets.kt     # Agregar widgets desde la app
            │   └── ui/
            │       ├── App.kt            # Navegación por secciones y diálogos
            │       ├── MiCarrera.kt      # Pantalla principal + calculadora de meta
            │       ├── Carreras.kt       # Alta (universidad › carrera › acople), isologo, pestañas del plan
            │       ├── Estadisticas.kt   # Gráficos
            │       ├── Festejo.kt        # Confeti y carteles al aprobar
            │       ├── Asignaturas.kt
            │       ├── Calendario.kt
            │       ├── Editores.kt       # Ficha de materia, asistencia, horarios, notas, formularios
            │       ├── Ajustes.kt        # Perfil, carrera, apariencia, widgets, backup, permisos
            │       ├── Comunes.kt        # Componentes reutilizables (tarjetas, chips, listas…)
            │       └── theme/            # Paleta (generada desde FigCraft), tipografía Geist, tema
            └── res/
                ├── drawable/             # Logo e isologo (vectores), íconos, notificación, splash, fondos
                ├── mipmap-anydpi-v26/    # Íconos adaptativos (uno por estilo y color)
                ├── font/geist.ttf
                ├── layout/notif_unaj.xml # Diseño de las notificaciones
                └── xml/widget_*.xml      # Metadatos de cada widget
```

---

## Stack técnico

| Área | Tecnología |
|---|---|
| Lenguaje | Kotlin 2.3 (Kotlin integrado de AGP 9) |
| UI | Jetpack Compose (BOM 2026.11.01), Material 3 |
| Widgets | Jetpack Glance 1.2.0 |
| Persistencia | Room 2.8.5 (KSP 2.3.14) sobre SQLite |
| Tareas y alarmas | WorkManager 2.12.0 + AlarmManager |
| Serialización | kotlinx.serialization 1.13.0 (plan y backup) |
| Splash | androidx.core:core-splashscreen 1.2.0 |
| Build | Android Gradle Plugin 9.5.3, Gradle 9.9.3 |
| SDK | `minSdk` 26 (Android 8.0), `targetSdk` 37, `compileSdk` 37.1 |
| Diseño | Archivo de FigCraft (colores, componentes, logos y widgets) |
| Tipografía | Geist (fuente variable) |

- **Paquete:** `io.github.fleitasklisch.cursada`. La versión de desarrollo usa `io.github.fleitasklisch.cursada.dev` y se llama «Cursada dev», así que puede convivir en el mismo teléfono con la publicada.
- **Versión:** la base está en `frontend/gradle.properties` (`cursada.version=1.0`). En local compila como `1.0-dev`; GitHub Actions publica `1.0.<número de build>`.

---

## Compilar e instalar

### Requisitos

- **JDK 21.**
- **Android SDK** con:
  - `platforms;android-37.1` (lo exige el Compose BOM 2026.11)
  - `build-tools;37.0.0`
  - `platform-tools` (adb)
- Con la CLI nueva `android` se instala así:
  ```bash
  android sdk install "platforms;android-37.1" "build-tools;37.0.0" platform-tools
  ```
  `sdkmanager` está deprecado, pero también sirve.
- **`frontend/local.properties`** apuntando al SDK:
  ```properties
  sdk.dir=/ruta/a/Android/Sdk
  ```

### Variables de entorno

Si no las tenés en tu `~/.bashrc`, exportalas antes de compilar:

```bash
export JAVA_HOME=~/opt/jdk          # o donde tengas el JDK 21
export ANDROID_HOME=~/Android/Sdk
export PATH="$JAVA_HOME/bin:$ANDROID_HOME/platform-tools:$PATH"
```

### Compilar

```bash
cd frontend
./gradlew assembleDebug
# APK: app/build/outputs/apk/debug/app-debug.apk  (Cursada dev)
```

El build de release (`assembleRelease`) usa R8 para achicar el APK y necesita las variables de firma de [Releases y actualizaciones](#releases-y-actualizaciones). Sin ellas, sale sin firmar.

`proguard-rules.pro` conserva las clases de los widgets (`GlanceAppWidget` y sus receivers). Glance identifica cada widget por el nombre de su clase; si R8 las fusiona en una sola, todos los widgets terminan mostrando el mismo contenido.

### Instalar en el teléfono (depuración inalámbrica)

1. En el teléfono, activá **Opciones de desarrollador** › **Depuración inalámbrica**.
2. Vinculá la compu con el código de seis dígitos:
   ```bash
   adb pair <IP>:<PUERTO_DE_VINCULACIÓN>     # pide el código de 6 dígitos
   adb connect <IP>:<PUERTO_DE_CONEXIÓN>     # el puerto que aparece en la pantalla principal de Depuración inalámbrica
   ```
   El puerto de conexión cambia cada vez que reactivás la depuración.
3. Instalá el APK:
   ```bash
   adb install -r app/build/outputs/apk/debug/app-debug.apk
   ```
   Si `adb devices` lista el mismo teléfono dos veces, usá `adb -s <IP>:<PUERTO> …`.

Instalar encima de una versión anterior (`-r`) **conserva los datos**: Room aplica las migraciones.

---

## Releases y actualizaciones

### Ramas
- **`dev`:** donde se trabaja. Hacer push a `dev` no dispara nada.
- **`main`:** cada push (o merge de `dev`) dispara la Action [`release.yml`](.github/workflows/release.yml). La Action:
  1. compila el APK de release firmado y con R8;
  2. le pone la versión `v<cursada.version>.<número de build>` (por ejemplo `v1.0.3`);
  3. crea el release en GitHub con el APK dos veces: `cursada-v1.0.3.apk` y una copia `cursada.apk`, de nombre fijo, para que `releases/latest/download/cursada.apk` siempre baje la última. Las notas van en español: las viñetas («- …») de la descripción de cada commit desde el release anterior (si ninguno tiene viñetas, los títulos). Para que un cambio aparezca en las notas, escribilo como viñeta en el commit.

También se puede lanzar a mano desde la pestaña **Actions › Release APK › Run workflow**.

Para publicar:
```bash
git checkout main && git merge dev && git push && git checkout dev
```

Para pasar de `1.0.x` a `1.1.x`, cambiá `cursada.version` en `frontend/gradle.properties`.

### Firma
Todas las versiones tienen que firmarse **con la misma clave**. Si no, Android no deja actualizar encima y hay que desinstalar, perdiendo los datos.

- La clave **no está en el repositorio** (`.gitignore` excluye `*.jks`). GitHub Actions la recibe desde estos secretos (Settings › Secrets and variables › Actions):

| Secreto | Contenido |
|---|---|
| `KEYSTORE_BASE64` | El archivo `.jks` en base64 (`base64 -w0 cursada-release.jks`) |
| `KEYSTORE_PASSWORD` | Contraseña del keystore |
| `KEY_ALIAS` | Alias de la clave (`cursada`) |
| `KEY_PASSWORD` | Contraseña de la clave |

- Para firmar en local, exportá `KEYSTORE_PATH` (ruta al `.jks`) y los otros tres valores, y corré `./gradlew assembleRelease`.
- **Guardá una copia del `.jks` y sus contraseñas** fuera de la compu (un gestor de contraseñas, por ejemplo). Si se pierde, no se pueden publicar más actualizaciones.

### Actualizaciones dentro de la app
- **Aviso automático:** una vez por día, solo con conexión, la app consulta `api.github.com/repos/fleitasklisch/cursada-economia/releases/latest`. Si hay una versión mayor que la instalada, muestra una notificación (una sola vez por versión).
- **Ajustes › Actualizaciones:**
  - muestra la versión instalada;
  - tiene un switch para el aviso automático;
  - tiene el botón **«Buscar actualizaciones»**. Si hay una versión nueva, muestra las novedades y **«Descargar e instalar»**, que baja el APK con el navegador. Al abrirlo, Android pide permiso para instalar y actualiza encima, conservando los datos.
- **Versión de desarrollo:** no recibe avisos.
- **Alternativa:** [Obtainium](https://github.com/ImranR98/Obtainium) también funciona con la URL del repositorio, sin hacer nada extra.

---

## El plan de estudios (backend)

`backend/` tiene todo lo estático: `universidades.json` (la lista del alta, con el tema de cada universidad) y un archivo por carrera en `carreras/`. Economía está en la versión **«Cohorte 2020 en adelante · Res. CS N° 101/19»**.

- **No es un servidor:** la carpeta se empaqueta como *asset* en el APK con esta línea de `app/build.gradle.kts`:
  ```kotlin
  sourceSets.getByName("main").assets.directories.add(rootProject.file("../backend").path)
  ```
- **Para actualizarlo:** editás el JSON y recompilás.
- **Para sumar una carrera:** agregás su archivo en `carreras/` y su id en la universidad de `universidades.json`. Si comparte materias con otra, usá los mismos códigos y declaralo en `acoples`.

### universidades.json

```jsonc
{
  "temaPorDefecto": { "nombre": "Azul Cursada", "escala": { "50": "#F0F8FD", …, "950": "#092F45" } },
  "universidades": [
    { "id": "unq", "sigla": "UNQ", "nombre": "Universidad Nacional de Quilmes", "corto": "Univ. Nacional de Quilmes",
      "lugar": "Bernal y virtual", "carreras": ["unq-tuce", "unq-administracion"],
      "tema": { "nombre": "Bordó", "icono": "bordo", "escala": { "50": "#FDF3F4", …, "950": "#3D0D18" }, "logo": "500", "progreso": "300" } }
  ]
}
```

- **`tema`:** la escala de 11 tonos (la colección «Tema» de FigCraft), más qué tono usan el logo y la barra de progreso de la tarjeta. Sin `tema`, la universidad usa el azul de Cursada.
- **`icono`:** qué variante de ícono le corresponde (`azul` o `bordo`, las que hay en `res/mipmap-anydpi-v26`).

### Campos principales de una carrera

```jsonc
{
  "version": 1,
  "universidad": "Universidad Nacional Arturo Jauretche",
  "carrera": "Licenciatura en Economía",
  "plan": "...",
  "duracionAnios": 5,
  "tituloIntermedio": { "nombre": "Analista Económico/a", "hasta": "21" },
  "notaAprobacion": 4,
  "asistenciaMinima": 75,
  "regularidad": { "cuatrimestres": 4, "intentosFinal": 3, "fuente": "Reglamento Académico UNAJ (Res. CS 43/14) …" },
  "materias": [
    { "codigo": "1", "nombre": "…", "anio": 1, "horas": 4, "horasTotales": 64, "correlativas": [] },
    { "codigo": "22", "nombre": "…", "anio": 3, "correlativas": ["1-17", "19"] },
    { "codigo": "35", "nombre": "Optativa I", "anio": 5, "slotOptativa": "I" }
  ],
  "optativas": [
    { "codigo": "I-A", "nombre": "…", "slot": "I", "orientacion": "…" }
  ],
  "extracurriculares": [
    { "codigo": "IG001", "nombre": "Inglés" },
    { "codigo": "IF001", "nombre": "Informática" }
  ]
}
```

- **Contenido:** 38 materias obligatorias, 6 optativas y 2 extracurriculares.
- **`correlativas`:** acepta rangos como `"1-17"`, que se expanden a todas las obligatorias de ese rango.
- **Correlativa cumplida:** cuando la materia está **Regular** o **Aprobada**.
- **`slotOptativa` / `slot`:** «Optativa I» (35) y «Optativa II» (36) se cumplen aprobando **cualquier** optativa de ese slot.
- **`tituloIntermedio.hasta`:** el título intermedio pide aprobar las materias 1 a 21.
- **`regularidad`:** cuánto dura la regularidad (4 cuatrimestres = 24 meses desde que regularizás) y con cuántos finales desaprobados hay que recursar (3). Sale del Reglamento Académico de la UNAJ (Res. CS 43/14); si cambia, se actualiza acá.

Campos que agregan las carreras de la UNQ (todos opcionales):

```jsonc
{
  "id": "unq-administracion", "sigla": "UNQ", "corto": "Lic. en Administración",
  "etiqueta": "Licenciatura", "articulo": "la", "tipo": "grado",          // o "tecnicatura"
  "titulo": "Licenciado/a en Administración", "detalle": "UNQ · Virtual",
  "mostrarCodigos": false,
  "bloques": [
    { "id": "basico", "nombre": "Ciclo básico" },
    { "id": "nivel-2", "nombre": "Nivel II", "requisitos": [{ "bloque": "basico", "porcentaje": 100 }, { "bloque": "nivel-1", "porcentaje": 50 }] },
    { "id": "electivas", "nombre": "Electivas", "elegir": 4 }
  ],
  "materias": [
    { "codigo": "unq-contab1", "nombre": "Contabilidad I: Básica", "bloque": "basico" },
    { "codigo": "unq-adm-e1", "nombre": "Electiva 1", "slotOptativa": "E" }
  ],
  "optativas": [{ "codigo": "unq-impuestos1", "nombre": "Impuestos I", "bloque": "electivas", "slot": "E" }],
  "acoples": [{ "carrera": "unq-tuce" }]
}
```

- **`bloques`:** las pestañas del plan. Sin bloques (Economía), el plan se agrupa por año.
- **`elegir`:** cuántas materias del bloque hay que aprobar. Se representan con lugares en `materias` («Electiva 1» a «Electiva 4», `slotOptativa`): con dos electivas aprobadas se cumplen dos lugares.
- **`requisitos`:** porcentaje de finales aprobados de otros bloques que pide cualquier materia del bloque para cursarla.
- **`acoples`:** la otra carrera, más `electivas` (las que conviene elegir para que todo cuente en las dos) y `aviso` (el texto del paso 3 del alta y del plan).
- **`mostrarCodigos`:** si las materias se muestran con su número (Economía sí, porque las correlativas se piden por número).

---

## Base de datos

Es Room, archivo `unaj.db`, **versión 6**.

| Tabla | Contenido |
|---|---|
| `perfil` | `nombre`, `anioIngreso`, `promedioObjetivo`, `intermedioTramitado`, `tituloTramitado` (una sola fila, `id = 1`) |
| `cursada` | Por materia: `estado` (PENDIENTE/CURSANDO/REGULAR/APROBADA), `notaFinal`, `fechaAprobacion`, `comision`, `profesor`, `periodo`, `inicioCursada`, `finCursada`, `fechaRegularidad` (epochDay), `finalesDesaprobados` |
| `horario` | `codigo`, `diaSemana` (1 = lunes … 7 = domingo), `inicio`/`fin` (minutos desde las 00:00), `aula`, `modalidad` (PRESENCIAL/VIRTUAL) |
| `nota` | Parciales, recuperatorios y TPs: `codigo`, `tipo`, `valor`, `fecha`, `recupera` (en un recuperatorio, el `id` del parcial que reemplaza) |
| `evento` | Parciales, entregas, finales y trámites del calendario: `titulo`, `tipo` (PARCIAL/ENTREGA/FINAL/TRAMITE), `fechaHora`, `codigo`, `lugar` |
| `recordatorio` | `titulo`, `detalle`, `fechaHora`, `hecho`, `codigo` |
| `asistencia` | Excepciones por fecha: `codigo` + `fecha` (epochDay), `estado` (PRESENTE/AUSENTE/SIN_CLASE) |

### Migraciones

Las migraciones están en `data/db/Db.kt` y conservan los datos existentes.

- **1 → 2:** fechas de cursada, modalidad de los horarios y tabla `asistencia`.
- **2 → 3:** `perfil.promedioObjetivo`.
- **3 → 4:** `perfil.intermedioTramitado` y `perfil.tituloTramitado`.
- **4 → 5:** `cursada.fechaRegularidad` y `cursada.finalesDesaprobados`. Las materias que ya estaban regulares toman su fin de cursada como fecha de regularidad.
- **5 → 6:** `nota.recupera`. Cada recuperatorio que ya existía queda asociado al parcial de nota más baja de esa materia cargado antes que él.

Para agregar un campo:
1. Sumalo a la entidad con un valor por defecto.
2. Subí `version`.
3. Escribí una `Migration(n, n+1)` con el `ALTER TABLE` y agregala en `addMigrations(...)`.
4. Como las entidades son `@Serializable`, el valor por defecto también mantiene compatibles los backups viejos.

### Promedio
- **Cálculo:** el promedio es el `AVG` de las `notaFinal` entre 1 y 10. Lo que esté fuera de rango se ignora.
- **Meta:** «lo que te falta» son las obligatorias del plan todavía no aprobadas.

---

## Cómo funcionan algunas cosas por dentro

### Asistencia calculada
- **No hay una fila por clase:** `calcularAsistencia` recorre los días entre el inicio y el fin de la cursada y, para cada día que coincide con un horario, genera una clase.
- **Pasada o futura:** una clase es **pasada** si su hora de inicio ya llegó y **futura** si no.
- **Clases sin marcar:** las pasadas cuentan como presente.
- **Qué se guarda:** solo las excepciones (ausente, sin clase o lo respondido desde la notificación).
- **Porcentaje:** presentes / (presentes + ausentes). Las clases «sin clase» no cuentan.
- **Faltas que quedan:** `total × (100 − mínimo) / 100 − ausentes`, donde `total` son todas las clases de la cursada (pasadas y futuras) menos las «sin clase». Solo se calcula si hay fecha de fin.

### Alarmas puntuales
- **`setAlarmClock`:** las alarmas exactas usan `AlarmManager.setAlarmClock`.
  - ColorOS (OPPO/realme/OnePlus) y otras capas agregan hasta 1 hora de margen a `setExactAndAllowWhileIdle`.
  - Las alarmas tipo «despertador» se respetan al minuto.
  - Efecto secundario: en algunos teléfonos aparece el ícono de alarma en la barra de estado.
- **`Sincronizador.refrescar()`:** se llama después de cada cambio de datos y con cada alarma.
  - Arma la lista completa de alarmas futuras.
  - Cancela las que ya no corresponden y programa las nuevas.
  - Actualiza los widgets.
- **`MantenimientoWorker` (WorkManager, cada 3 h):** re-sincroniza por las dudas y manda las alertas de faltas. También corre apenas marcás «Ausente» desde la notificación.
- **`BootReceiver`:** re-sincroniza tras un reinicio, una actualización de la app o un cambio de hora o de zona horaria.

### Agregar widgets desde la app
- **Método:** usa `AppWidgetManager.requestPinAppWidget`.
- **Cola:** Android muestra un diálogo por widget, así que se encolan y se pide el siguiente cuando la app vuelve al frente.
- **Launchers incompatibles:** si el launcher no soporta pedidos de pin, Ajustes muestra cómo agregarlos a mano.

### Diseño
- **Origen:** los colores (`ui/theme/Color.kt`) se generaron desde las variables del archivo de FigCraft. Los logos se exportaron del mismo archivo.
- **Componentes:** los del diseño (Tab, Segmento, Asignatura, Estado materia, Recordatorio, etc.) están en `ui/Comunes.kt`.

---

## Problemas conocidos y consejos

- **Las notificaciones llegan tarde o no llegan:** en **Ajustes › Notificaciones puntuales**, activá las notificaciones y poné la batería «Sin restricciones».
  - En OPPO, Xiaomi, Samsung y similares, permití además la **actividad en segundo plano / inicio automático** desde la ficha de la app.
- **No llega la notificación de una clase:** fijate que la materia esté en **Cursando**, que tenga horario y que el día esté dentro de las fechas de cursada.
  - Las materias Aprobadas o Regulares no generan avisos de clase.
- **El ícono no se actualiza después de instalar una versión nueva:** es la caché del launcher. Reiniciá el launcher o el teléfono.
- **Antes de desinstalar o cambiar de teléfono:** hacé un backup desde Ajustes.
- **Fechas sugeridas de cursada:** las de inicio y fin son aproximadas (mediados de marzo a principios de julio, y mediados de agosto a principios de diciembre). Ajustalas al calendario académico oficial de cada año.
