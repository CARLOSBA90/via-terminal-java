# ViaTerminal

**ViaTerminal** es un dashboard gráfico de escritorio, diseñado en **JavaFX 17**, que sirve como gestor centralizado para automatizar y administrar secuencias de comandos de shell repetitivas. Olvidate de abrir múltiples ventanas de terminal o mantener complejos scripts Bash/CMD: ViaTerminal empaqueta tus flujos de trabajo en una interfaz atractiva (con estética "Kali Linux") y aísla los logs de cada proceso en tiempo real.

![ViaTerminal](https://img.shields.io/badge/Java-17-ED8B00?style=flat-square&logo=java&logoColor=white) 
![JavaFX](https://img.shields.io/badge/JavaFX-17-007396?style=flat-square) 
![Maven](https://img.shields.io/badge/Maven-3.8+-C71A22?style=flat-square&logo=apachemaven&logoColor=white)

---

## 🚀 Características Principales

- 🎛️ **Dashboard Interactivo:** Gestiona hasta 10 macros o cadenas de ejecución desde una lista unificada.
- ⚙️ **Configuración Visual (*In-App Editor*):** Creá, editá y eliminá tareas completas directamente con la UI. Todo se persiste de fondo en tu archivo `commands.json`.
- ▶️ **Start/Stop Estructurado:** Definí una lista de comandos para arrancar tu proceso y otra lista de comandos de limpieza para detenerlo ordenadamente.
- 🔒 **Protección Global de Hilos:** El motor bloquea la UI inteligente durante ejecuciones pesadas para evitar concurrencias indeseadas o condiciones de carrera (Solo puede correr una macro a la vez).
- 👁️ **Streaming de Logs Aislado:** Modal nativo que no frena la aplicación, mostrando qué sucede por detrás. Los comandos de stdout/stderr se intercalan en un scroll infinito de color verde neón.  
- 💾 **Exportación de Bitácoras:** Guardado a disco con un click (`.txt`), inyectando prefijos cronológicos a cada línea de log `[HH:mm:ss]`.
- 📦 **Standalone (Fat JAR):** Empaquetado portable con sus dependencias incluidas en un solo archivo `.jar`.

---

## 📸 Vistas de la Aplicación

### Pantalla Principal (Dashboard)
![Pantalla Principal](resources/main.jpg)
*Vista del dashboard central listando todas las macros configuradas, con indicadores de estado en tiempo real y componentes customizados (navbar propio).*

### Editor de Controles (Configuración)
![Editor de Tareas](resources/config.jpg)
*El editor permite agregar y modificar los comandos subyacentes asociados a los eventos de PLAY o STOP mediante amplios inputs (TextArea) amigables e interactivos.*

### Monitor de Ejecución (Transmisión de Logs)
![Terminal Modal](resources/console.jpg)
*Una ventana "modal" arrastrable y dedicada por macro. Intercepta directamente la consola del sistema (stdout/stderr) mostrando lo que ejecuta cada hilo por detrás, e incluye botones para la limpieza de consola rápida y guardado persistente cronometrado de bitácoras.*

---

## 🛠️ Instalación y Uso

### 1. Ejecutar utilizando el Fat JAR compilado
En la carpeta `/target` tendrás disponible el build final. Para ejecutarlo simplemente utilizá:

```sh
java -jar target/via-terminal-1.0.0-SNAPSHOT.jar
```
*(Se precisa de Java 17+ instalado en tu sistema).*

### 2. Construir el proyecto localmente (Maven)
Si planeas modificar el código o no tenías el JAR generado de antemano, usá los objetivos de maven de limpieza y empaquetado.

```sh
mvn clean package -DskipTests
```
Esto autogenerará el *Fat JAR* (gracias a `maven-shade-plugin`).

---

## 📁 Archivo de Configuración (`commands.json`)

Por defecto, si iniciás y configuras la Terminal en una carpeta donde no encuentre nada, la app creará un `commands.json` automático para que veas la base de cómo funciona. De todas formas, ya no debés tocarlo manualmente si no quieres gracias al botón **NUEVA TAREA** y los iconos de ✏️ (Editar). 

La estructura nativa es la siguiente:

```json
{
  "workingDirectory": "C:\\Ruta\\A\\Tu\\Proyecto",
  "tasks": [
    {
      "id": "run_backend",
      "name": "Levantar Backend Spring",
      "play": [
        { "label": "Compilar", "command": "mvn clean install" },
        { "label": "Correr Servidor", "command": "java -jar app.jar" }
      ],
      "stop": [
        { "label": "Limpiar Puertos", "command": "taskkill /F /IM java.exe" }
      ]
    }
  ]
}
```

- **`workingDirectory`:** Directorio raíz en el que se gatillarán las llamadas a tu consola. Puede reconfigurarse en vivo clickeando la tuerca u opciones de la carpeta arriba a la derecha.
- **`tasks`:** El contenedor de las tareas.
  - **`play`**: Ejecuta línea a línea de forma síncrona. Si el primero da error, la cadena se cae ordenadamente indicando un fallo (✗). 
  - **`stop`**: Son hooks o comandos que corren *sólo* cuando clickeas el botón (■ STOP). Si la tarea estaba atrapada, el sistema de antemano lanza un `process.destroyForcibly()` local, y luego ejecuta estos comandos de limpieza.

---

## 💡 Ejemplos de Casos de Uso Comunes

### Despliegue de Entorno Completo (Node + Docker)
Supongamos que tenés una página React y contenedores en Docker:
- **PLAY:**
  - *"Levantar Base de Datos"*: `docker-compose up -d`
  - *"Instalar Deps"*: `npm i`
  - *"Iniciar Front"*: `npm start`
- **STOP:**
  - *"Bajar Docker"*: `docker-compose down`

### Git Commit Semi-Automático
- **PLAY:**
  - *"Stage Everything"*: `git add .`
  - *"Auto Mssg"*: `git commit -m "Auto Update"`
  - *"Pushing"*: `git push origin main`

### Automatización de Backups
- **PLAY:**
  - *"Sippear Carpeta"*: `tar -czvf respaldo.tar.gz ./Documentos`
  - *"Enviar a Remoto"*: `scp respaldo.tar.gz server:/backups/` 
  - *"Feedback Local"*: `echo RESPALDO FINALIZADO`

---

## 💻 Tech Stack
- **Lenguaje:** Java 17
- **UI:** JavaFX (`javafx-controls`, `javafx-fxml`) utilizando `openjfx` 17.0.10.  Stylesheets (`main.css`) fuertemente estilizados con esquemas Cyan/Carmesí por defecto.
- **Motor de persistencia:** Colecciones `Record` de Java + `jackson-databind` (2.x) para un encripto fluido del modelo.
- **Manejo de hilos:** ProcessBuilder local envolviendo de manera nativa los OS.

_Desarrollado para la automatización e intercepción de logs limpia y unificada._
