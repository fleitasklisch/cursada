package io.github.fleitasklisch.cursada.data.db

import android.content.Context
import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.room.Database
import androidx.room.Delete
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.Serializable
import androidx.room.Transaction

/* ---------- Datos personales del usuario (SQLite interno, 100 % offline) ---------- */

@Serializable
@Entity(tableName = "perfil")
data class Perfil(
  @PrimaryKey val id: Int = 1, val nombre: String = "", val anioIngreso: Int? = null, val promedioObjetivo: Double? = null,
  @ColumnInfo(defaultValue = "0") val intermedioTramitado: Boolean = false,
  @ColumnInfo(defaultValue = "0") val tituloTramitado: Boolean = false,
)

enum class Estado { PENDIENTE, CURSANDO, REGULAR, APROBADA }

/** Estado de cada materia del plan para este usuario (la clave es el código del JSON). */
@Serializable
@Entity(tableName = "cursada")
data class Cursada(
  @PrimaryKey val codigo: String,
  val estado: Estado = Estado.PENDIENTE,
  val notaFinal: Double? = null,
  val fechaAprobacion: Long? = null, // epoch millis
  val comision: String = "",
  val profesor: String = "",
  val periodo: String = "", // p. ej. "2.º cuatrimestre 2026"
  val clasesTotales: Int = 0, // v1 (sin uso desde v2)
  val clasesPresente: Int = 0, // v1 (sin uso desde v2)
  val inicioCursada: Long? = null, // epochDay
  val finCursada: Long? = null, // epochDay
  val fechaRegularidad: Long? = null, // epochDay en que quedó regular (desde ahí corre el vencimiento)
  @ColumnInfo(defaultValue = "0") val finalesDesaprobados: Int = 0,
)

enum class Modalidad { PRESENCIAL, VIRTUAL }

enum class EstadoAsistencia { PRESENTE, AUSENTE, SIN_CLASE }

/** Solo se guardan las excepciones o lo marcado desde la notificación: lo no marcado cuenta como presente. */
@Serializable
@Entity(tableName = "asistencia", primaryKeys = ["codigo", "fecha"])
data class Asistencia(val codigo: String, val fecha: Long, val estado: EstadoAsistencia)

/** Bloque semanal de clase. diaSemana: 1 = lunes … 7 = domingo; horas en minutos desde 00:00. */
@Serializable
@Entity(tableName = "horario")
data class Horario(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val codigo: String,
  val diaSemana: Int,
  val inicio: Int,
  val fin: Int,
  val aula: String = "",
  @ColumnInfo(defaultValue = "PRESENCIAL") val modalidad: Modalidad = Modalidad.PRESENCIAL,
)

enum class TipoNota { PARCIAL, RECUPERATORIO, TP }

@Serializable
@Entity(tableName = "nota")
data class Nota(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val codigo: String,
  val tipo: TipoNota = TipoNota.PARCIAL,
  val valor: Double,
  val fecha: Long = System.currentTimeMillis(),
  /** Solo en recuperatorios: id de la nota del parcial que recupera (su nota reemplaza a la del parcial). */
  val recupera: Long? = null,
)

enum class TipoEvento { PARCIAL, ENTREGA, FINAL, TRAMITE }

@Serializable
@Entity(tableName = "evento")
data class Evento(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val titulo: String,
  val tipo: TipoEvento,
  val fechaHora: Long,
  val codigo: String? = null,
  val lugar: String = "",
)

@Serializable
@Entity(tableName = "recordatorio")
data class Recordatorio(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val titulo: String,
  val detalle: String = "",
  val fechaHora: Long,
  val hecho: Boolean = false,
  val codigo: String? = null,
)

/** Copia de seguridad de todo lo personal (el plan de estudios no hace falta: viene en la app). */
@Serializable
data class Backup(
  val formato: Int = 1,
  val app: String = "Cursada",
  val creado: String,
  val versionBase: Int,
  val perfil: Perfil?,
  val cursadas: List<Cursada>,
  val horarios: List<Horario>,
  val notas: List<Nota>,
  val eventos: List<Evento>,
  val recordatorios: List<Recordatorio>,
  val asistencias: List<Asistencia>,
  /** Carrera, acople y apariencia (desde que hay varias carreras). */
  val seleccion: io.github.fleitasklisch.cursada.data.Seleccion? = null,
) {
  companion object {
    /** «UNAJ Economía»: backups de cuando la app se llamaba así. */
    val NOMBRES = setOf("Cursada", "UNAJ Economía")
  }
}

@Dao
interface UnajDao {
  @Query("SELECT * FROM perfil WHERE id = 1") fun perfil(): Flow<Perfil?>
  @Upsert suspend fun guardarPerfil(p: Perfil)

  @Query("SELECT * FROM cursada") fun cursadas(): Flow<List<Cursada>>
  @Query("SELECT * FROM cursada") suspend fun cursadasAhora(): List<Cursada>
  @Query("SELECT * FROM cursada WHERE codigo = :codigo") fun cursada(codigo: String): Flow<Cursada?>
  @Query("SELECT * FROM cursada WHERE codigo = :codigo") suspend fun cursadaAhora(codigo: String): Cursada?
  @Upsert suspend fun guardarCursada(c: Cursada)

  /** Promedio automático: solo finales aprobados con nota. */
  @Query("SELECT AVG(notaFinal) FROM cursada WHERE estado = 'APROBADA' AND notaFinal BETWEEN 1 AND 10")
  fun promedio(): Flow<Double?>

  @Query("SELECT * FROM horario ORDER BY diaSemana, inicio") fun horarios(): Flow<List<Horario>>
  @Query("SELECT * FROM horario ORDER BY diaSemana, inicio") suspend fun horariosAhora(): List<Horario>
  @Insert suspend fun insertarHorario(h: Horario): Long
  @Delete suspend fun borrarHorario(h: Horario)

  @Query("SELECT * FROM asistencia") fun asistencias(): Flow<List<Asistencia>>
  @Query("SELECT * FROM asistencia") suspend fun asistenciasAhora(): List<Asistencia>
  @Upsert suspend fun guardarAsistencia(a: Asistencia)
  @Query("DELETE FROM asistencia WHERE codigo = :codigo AND fecha = :fecha") suspend fun borrarAsistencia(codigo: String, fecha: Long)

  @Query("SELECT * FROM nota ORDER BY fecha") fun notas(): Flow<List<Nota>>
  @Insert suspend fun insertarNota(n: Nota): Long
  @Delete suspend fun borrarNota(n: Nota)

  @Query("SELECT * FROM evento ORDER BY fechaHora") fun eventos(): Flow<List<Evento>>
  @Query("SELECT * FROM evento WHERE fechaHora >= :desde ORDER BY fechaHora") suspend fun eventosDesde(desde: Long): List<Evento>
  @Query("SELECT * FROM evento WHERE id = :id") suspend fun evento(id: Long): Evento?
  @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun guardarEvento(e: Evento): Long
  @Delete suspend fun borrarEvento(e: Evento)

  @Query("SELECT * FROM recordatorio ORDER BY hecho, fechaHora") fun recordatorios(): Flow<List<Recordatorio>>
  @Query("SELECT * FROM recordatorio WHERE hecho = 0 ORDER BY fechaHora") suspend fun pendientesAhora(): List<Recordatorio>
  @Query("SELECT * FROM recordatorio WHERE id = :id") suspend fun recordatorio(id: Long): Recordatorio?
  @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun guardarRecordatorio(r: Recordatorio): Long
  @Query("UPDATE recordatorio SET hecho = :hecho WHERE id = :id") suspend fun marcarHecho(id: Long, hecho: Boolean)
  @Delete suspend fun borrarRecordatorio(r: Recordatorio)

  /* ---------- Backup ---------- */
  @Query("SELECT * FROM perfil WHERE id = 1") suspend fun perfilAhora(): Perfil?
  @Query("SELECT * FROM nota") suspend fun notasAhora(): List<Nota>
  @Query("SELECT * FROM evento") suspend fun eventosAhora(): List<Evento>
  @Query("SELECT * FROM recordatorio") suspend fun recordatoriosAhora(): List<Recordatorio>

  @Query("DELETE FROM perfil") suspend fun vaciarPerfil()
  @Query("DELETE FROM cursada") suspend fun vaciarCursadas()
  @Query("DELETE FROM horario") suspend fun vaciarHorarios()
  @Query("DELETE FROM nota") suspend fun vaciarNotas()
  @Query("DELETE FROM evento") suspend fun vaciarEventos()
  @Query("DELETE FROM recordatorio") suspend fun vaciarRecordatorios()
  @Query("DELETE FROM asistencia") suspend fun vaciarAsistencias()

  @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertarCursadas(l: List<Cursada>)
  @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertarHorarios(l: List<Horario>)
  @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertarNotas(l: List<Nota>)
  @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertarEventos(l: List<Evento>)
  @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertarRecordatorios(l: List<Recordatorio>)
  @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertarAsistencias(l: List<Asistencia>)

  /** Reemplaza todos los datos personales por los del backup, todo o nada. */
  @Transaction
  suspend fun reemplazarTodo(b: Backup) {
    vaciarPerfil(); vaciarCursadas(); vaciarHorarios(); vaciarNotas(); vaciarEventos(); vaciarRecordatorios(); vaciarAsistencias()
    b.perfil?.let { guardarPerfil(it) }
    insertarCursadas(b.cursadas); insertarHorarios(b.horarios); insertarNotas(b.notas)
    insertarEventos(b.eventos); insertarRecordatorios(b.recordatorios); insertarAsistencias(b.asistencias)
  }
}

@Database(
  entities = [Perfil::class, Cursada::class, Horario::class, Nota::class, Evento::class, Recordatorio::class, Asistencia::class],
  version = 6,
  exportSchema = false,
)
abstract class UnajDb : RoomDatabase() {
  /** v2: asistencia por fecha, fechas de cursada y modalidad del horario (conserva los datos de v1). */
  object V1_V2 : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
      db.execSQL("ALTER TABLE cursada ADD COLUMN inicioCursada INTEGER")
      db.execSQL("ALTER TABLE cursada ADD COLUMN finCursada INTEGER")
      db.execSQL("ALTER TABLE horario ADD COLUMN modalidad TEXT NOT NULL DEFAULT 'PRESENCIAL'")
      db.execSQL("CREATE TABLE IF NOT EXISTS `asistencia` (`codigo` TEXT NOT NULL, `fecha` INTEGER NOT NULL, `estado` TEXT NOT NULL, PRIMARY KEY(`codigo`, `fecha`))")
    }
  }

  /** v3: promedio de carrera que el usuario quiere alcanzar. */
  object V2_V3 : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) = db.execSQL("ALTER TABLE perfil ADD COLUMN promedioObjetivo REAL")
  }

  /** v4: si ya tramitó el título intermedio y el de grado. */
  object V3_V4 : Migration(3, 4) {
    override fun migrate(db: SupportSQLiteDatabase) {
      db.execSQL("ALTER TABLE perfil ADD COLUMN intermedioTramitado INTEGER NOT NULL DEFAULT 0")
      db.execSQL("ALTER TABLE perfil ADD COLUMN tituloTramitado INTEGER NOT NULL DEFAULT 0")
    }
  }

  /** v5: fecha de regularidad (para avisar del vencimiento) y finales desaprobados. */
  object V4_V5 : Migration(4, 5) {
    override fun migrate(db: SupportSQLiteDatabase) {
      db.execSQL("ALTER TABLE cursada ADD COLUMN fechaRegularidad INTEGER")
      db.execSQL("ALTER TABLE cursada ADD COLUMN finalesDesaprobados INTEGER NOT NULL DEFAULT 0")
      // Las que ya estaban regulares: tomamos el fin de cursada como fecha de regularidad.
      db.execSQL("UPDATE cursada SET fechaRegularidad = finCursada WHERE estado = 'REGULAR' AND finCursada IS NOT NULL")
    }
  }

  /** v6: el recuperatorio indica qué parcial recupera. */
  object V5_V6 : Migration(5, 6) {
    override fun migrate(db: SupportSQLiteDatabase) {
      db.execSQL("ALTER TABLE nota ADD COLUMN recupera INTEGER")
      // Los recuperatorios que ya existían recuperan el parcial más bajo cargado antes que ellos.
      db.execSQL(
        "UPDATE nota SET recupera = (SELECT p.id FROM nota p WHERE p.codigo = nota.codigo AND p.tipo = 'PARCIAL' " +
          "AND p.fecha <= nota.fecha ORDER BY p.valor, p.fecha LIMIT 1) WHERE tipo = 'RECUPERATORIO'",
      )
    }
  }

  abstract fun dao(): UnajDao

  companion object {
    @Volatile private var instancia: UnajDb? = null
    fun get(context: Context): UnajDb = instancia ?: synchronized(this) {
      instancia ?: Room.databaseBuilder(context.applicationContext, UnajDb::class.java, "unaj.db").addMigrations(V1_V2, V2_V3, V3_V4, V4_V5, V5_V6).build().also { instancia = it }
    }
  }
}
