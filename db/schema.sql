-- SystemHospital schema
-- Creates the database, tables, constraints, and fictional seed data.
-- Run with sqlcmd (quoted identifiers enabled: -I).
-- Application login is created separately by db/init-db.sh using environment variables.

SET NOCOUNT ON;
SET QUOTED_IDENTIFIER ON;
SET ANSI_NULLS ON;
GO

IF DB_ID(N'SystemHospital') IS NULL
BEGIN
    CREATE DATABASE SystemHospital;
END
GO

USE SystemHospital;
GO

SET QUOTED_IDENTIFIER ON;
SET ANSI_NULLS ON;
GO

IF OBJECT_ID(N'dbo.Usuarios', N'U') IS NULL
BEGIN
    CREATE TABLE dbo.Usuarios (
        ID               INT IDENTITY(1,1) NOT NULL PRIMARY KEY,
        nombre           NVARCHAR(100)     NOT NULL,
        apellido         NVARCHAR(100)     NOT NULL,
        correo           NVARCHAR(150)     NOT NULL,
        contrasena       NVARCHAR(100)     NOT NULL,
        DNI              NVARCHAR(20)      NOT NULL,
        FechaNacimiento  DATE              NULL,
        genero           NVARCHAR(20)      NULL,
        Altura           DECIMAL(5,2)      NULL,
        peso             DECIMAL(6,2)      NULL,
        Tipo_de_Sangre   NVARCHAR(5)       NULL,
        foto_perfil      NVARCHAR(MAX)     NULL,
        rol              NVARCHAR(20)      NOT NULL CONSTRAINT DF_Usuarios_rol DEFAULT (N'titular'),
        doctor_id        INT               NULL,
        CONSTRAINT UQ_Usuarios_correo UNIQUE (correo),
        CONSTRAINT UQ_Usuarios_DNI UNIQUE (DNI),
        CONSTRAINT CK_Usuarios_rol CHECK (rol IN (N'titular', N'medico')),
        CONSTRAINT CK_Usuarios_rol_doctor CHECK (
            (rol = N'titular' AND doctor_id IS NULL)
            OR (rol = N'medico' AND doctor_id IS NOT NULL)
        )
    );
END
GO

IF OBJECT_ID(N'dbo.Usuarios', N'U') IS NOT NULL
   AND COL_LENGTH(N'dbo.Usuarios', N'rol') IS NULL
BEGIN
    ALTER TABLE dbo.Usuarios ADD rol NVARCHAR(20) NOT NULL
        CONSTRAINT DF_Usuarios_rol DEFAULT (N'titular');
END
GO

IF OBJECT_ID(N'dbo.Usuarios', N'U') IS NOT NULL
   AND COL_LENGTH(N'dbo.Usuarios', N'doctor_id') IS NULL
BEGIN
    ALTER TABLE dbo.Usuarios ADD doctor_id INT NULL;
END
GO

IF OBJECT_ID(N'dbo.Usuarios', N'U') IS NOT NULL
   AND NOT EXISTS (
        SELECT 1 FROM sys.check_constraints
        WHERE name = N'CK_Usuarios_rol' AND parent_object_id = OBJECT_ID(N'dbo.Usuarios')
   )
BEGIN
    ALTER TABLE dbo.Usuarios ADD CONSTRAINT CK_Usuarios_rol CHECK (rol IN (N'titular', N'medico'));
END
GO

IF OBJECT_ID(N'dbo.Pacientes', N'U') IS NULL
BEGIN
    CREATE TABLE dbo.Pacientes (
        ID               INT IDENTITY(1,1) NOT NULL PRIMARY KEY,
        Parentesco       NVARCHAR(40)      NOT NULL,
        DNI              NVARCHAR(20)      NOT NULL,
        Genero           NVARCHAR(20)      NULL,
        ApellidoPat      NVARCHAR(80)      NULL,
        ApellidoMat      NVARCHAR(80)      NULL,
        Nombre           NVARCHAR(100)     NOT NULL,
        FechaNacimiento  DATE              NULL,
        Correo           NVARCHAR(150)     NULL,
        Telefono         NVARCHAR(30)      NULL,
        Direccion        NVARCHAR(200)     NULL,
        Motivo_consulta  NVARCHAR(250)     NULL,
        usuario_id       INT               NOT NULL,
        activo           BIT               NOT NULL CONSTRAINT DF_Pacientes_activo DEFAULT (1),
        peso             DECIMAL(6,2)      NULL,
        altura           DECIMAL(5,2)      NULL,
        Tipo_de_Sangre   NVARCHAR(5)       NULL,
        CONSTRAINT FK_Pacientes_Usuarios FOREIGN KEY (usuario_id) REFERENCES dbo.Usuarios (ID),
        CONSTRAINT UQ_Pacientes_usuario_DNI UNIQUE (usuario_id, DNI),
        CONSTRAINT UQ_Pacientes_DNI UNIQUE (DNI)
    );
END
GO

IF OBJECT_ID(N'dbo.Pacientes', N'U') IS NOT NULL
   AND COL_LENGTH(N'dbo.Pacientes', N'activo') IS NULL
BEGIN
    ALTER TABLE dbo.Pacientes ADD activo BIT NOT NULL
        CONSTRAINT DF_Pacientes_activo DEFAULT (1);
END
GO

IF OBJECT_ID(N'dbo.Pacientes', N'U') IS NOT NULL
   AND COL_LENGTH(N'dbo.Pacientes', N'peso') IS NULL
BEGIN
    ALTER TABLE dbo.Pacientes ADD peso DECIMAL(6,2) NULL;
END
GO

IF OBJECT_ID(N'dbo.Pacientes', N'U') IS NOT NULL
   AND COL_LENGTH(N'dbo.Pacientes', N'altura') IS NULL
BEGIN
    ALTER TABLE dbo.Pacientes ADD altura DECIMAL(5,2) NULL;
END
GO

IF OBJECT_ID(N'dbo.Pacientes', N'U') IS NOT NULL
   AND COL_LENGTH(N'dbo.Pacientes', N'Tipo_de_Sangre') IS NULL
BEGIN
    ALTER TABLE dbo.Pacientes ADD Tipo_de_Sangre NVARCHAR(5) NULL;
END
GO

IF OBJECT_ID(N'dbo.Pacientes', N'U') IS NOT NULL
   AND NOT EXISTS (
        SELECT 1
        FROM sys.indexes
        WHERE name = N'UQ_Pacientes_DNI'
          AND object_id = OBJECT_ID(N'dbo.Pacientes')
   )
   AND NOT EXISTS (
        SELECT DNI
        FROM dbo.Pacientes
        GROUP BY DNI
        HAVING COUNT(*) > 1
   )
BEGIN
    CREATE UNIQUE INDEX UQ_Pacientes_DNI ON dbo.Pacientes (DNI);
END
GO

IF OBJECT_ID(N'dbo.Doctores', N'U') IS NULL
BEGIN
    CREATE TABLE dbo.Doctores (
        ID             INT IDENTITY(1,1) NOT NULL PRIMARY KEY,
        nombre         NVARCHAR(120)     NOT NULL,
        especialidad   NVARCHAR(80)      NOT NULL,
        CML            NVARCHAR(30)      NULL,
        celular        NVARCHAR(30)      NULL,
        correo         NVARCHAR(150)     NULL,
        imagen         NVARCHAR(250)     NULL,
        activo         BIT               NOT NULL CONSTRAINT DF_Doctores_activo DEFAULT (1),
        bio            NVARCHAR(500)     NULL,
        rating         DECIMAL(3,2)      NULL,
        precio         DECIMAL(10,2)     NOT NULL,
        avatar_emoji   NVARCHAR(16)      NULL,
        duracion_min   INT               NOT NULL CONSTRAINT DF_Doctores_duracion DEFAULT (30)
    );
END
GO

IF OBJECT_ID(N'dbo.Usuarios', N'U') IS NOT NULL
   AND OBJECT_ID(N'dbo.Doctores', N'U') IS NOT NULL
   AND NOT EXISTS (
        SELECT 1 FROM sys.foreign_keys
        WHERE name = N'FK_Usuarios_Doctores' AND parent_object_id = OBJECT_ID(N'dbo.Usuarios')
   )
BEGIN
    ALTER TABLE dbo.Usuarios
        ADD CONSTRAINT FK_Usuarios_Doctores FOREIGN KEY (doctor_id) REFERENCES dbo.Doctores (ID);
END
GO

IF OBJECT_ID(N'dbo.Usuarios', N'U') IS NOT NULL
   AND NOT EXISTS (
        SELECT 1 FROM sys.check_constraints
        WHERE name = N'CK_Usuarios_rol_doctor' AND parent_object_id = OBJECT_ID(N'dbo.Usuarios')
   )
BEGIN
    ALTER TABLE dbo.Usuarios ADD CONSTRAINT CK_Usuarios_rol_doctor CHECK (
        (rol = N'titular' AND doctor_id IS NULL)
        OR (rol = N'medico' AND doctor_id IS NOT NULL)
    );
END
GO

IF OBJECT_ID(N'dbo.Horarios', N'U') IS NULL
BEGIN
    CREATE TABLE dbo.Horarios (
        ID           INT IDENTITY(1,1) NOT NULL PRIMARY KEY,
        doctor_id    INT               NOT NULL,
        dia_semana   NVARCHAR(15)      NOT NULL,
        hora_inicio  VARCHAR(5)        NOT NULL,
        hora_fin     VARCHAR(5)        NULL,
        activo       BIT               NOT NULL CONSTRAINT DF_Horarios_activo DEFAULT (1),
        CONSTRAINT FK_Horarios_Doctores FOREIGN KEY (doctor_id) REFERENCES dbo.Doctores (ID),
        CONSTRAINT UQ_Horarios_doctor_dia_hora UNIQUE (doctor_id, dia_semana, hora_inicio)
    );
END
GO

IF OBJECT_ID(N'dbo.Consultas', N'U') IS NULL
BEGIN
    CREATE TABLE dbo.Consultas (
        ID              INT IDENTITY(1,1) NOT NULL PRIMARY KEY,
        paciente_id     INT               NOT NULL,
        doctor_id       INT               NOT NULL,
        fecha           DATE              NOT NULL,
        hora            VARCHAR(5)        NOT NULL,
        motivo          NVARCHAR(250)     NULL,
        codigo_reserva  VARCHAR(20)       NOT NULL,
        metodo_pago     NVARCHAR(30)      NULL,
        estado          NVARCHAR(20)      NOT NULL CONSTRAINT DF_Consultas_estado DEFAULT (N'Reservada'),
        tipo_reserva    NVARCHAR(20)      NULL,
        CONSTRAINT FK_Consultas_Pacientes FOREIGN KEY (paciente_id) REFERENCES dbo.Pacientes (ID),
        CONSTRAINT FK_Consultas_Doctores FOREIGN KEY (doctor_id) REFERENCES dbo.Doctores (ID),
        CONSTRAINT UQ_Consultas_codigo_reserva UNIQUE (codigo_reserva),
        CONSTRAINT CK_Consultas_estado CHECK (estado IN (N'Reservada', N'Completada', N'Cancelada'))
    );
END
GO

-- Preserve appointment history: drop any ON DELETE CASCADE from Consultas.paciente_id.
DECLARE @fkPaciente SYSNAME;
SELECT @fkPaciente = fk.name
FROM sys.foreign_keys fk
INNER JOIN sys.foreign_key_columns fkc ON fkc.constraint_object_id = fk.object_id
INNER JOIN sys.columns c ON c.object_id = fkc.parent_object_id AND c.column_id = fkc.parent_column_id
WHERE fk.parent_object_id = OBJECT_ID(N'dbo.Consultas')
  AND c.name = N'paciente_id'
  AND fk.delete_referential_action = 1;

IF @fkPaciente IS NOT NULL
BEGIN
    DECLARE @dropFk NVARCHAR(400) = N'ALTER TABLE dbo.Consultas DROP CONSTRAINT ' + QUOTENAME(@fkPaciente);
    EXEC (@dropFk);
    ALTER TABLE dbo.Consultas
        ADD CONSTRAINT FK_Consultas_Pacientes FOREIGN KEY (paciente_id) REFERENCES dbo.Pacientes (ID);
END
GO

IF NOT EXISTS (
    SELECT 1
    FROM sys.indexes
    WHERE name = N'UX_Consultas_DoctorFechaHora_Activas'
      AND object_id = OBJECT_ID(N'dbo.Consultas')
)
BEGIN
    CREATE UNIQUE INDEX UX_Consultas_DoctorFechaHora_Activas
        ON dbo.Consultas (doctor_id, fecha, hora)
        WHERE estado <> N'Cancelada';
END
GO

IF NOT EXISTS (
    SELECT 1
    FROM sys.indexes
    WHERE name = N'UX_Consultas_PacienteFechaHora_Activas'
      AND object_id = OBJECT_ID(N'dbo.Consultas')
)
BEGIN
    CREATE UNIQUE INDEX UX_Consultas_PacienteFechaHora_Activas
        ON dbo.Consultas (paciente_id, fecha, hora)
        WHERE estado <> N'Cancelada';
END
GO

IF OBJECT_ID(N'dbo.Resenas', N'U') IS NULL
BEGIN
    CREATE TABLE dbo.Resenas (
        id              INT IDENTITY(1,1) NOT NULL PRIMARY KEY,
        consulta_id     INT               NOT NULL,
        paciente_id     INT               NOT NULL,
        doctor_id       INT               NOT NULL,
        puntuacion      INT               NOT NULL,
        comentario      NVARCHAR(500)     NULL,
        fecha_creacion  DATETIME2         NOT NULL CONSTRAINT DF_Resenas_fecha DEFAULT (SYSDATETIME()),
        CONSTRAINT UQ_Resenas_consulta UNIQUE (consulta_id),
        CONSTRAINT FK_Resenas_Consultas FOREIGN KEY (consulta_id) REFERENCES dbo.Consultas (ID),
        CONSTRAINT FK_Resenas_Pacientes FOREIGN KEY (paciente_id) REFERENCES dbo.Pacientes (ID),
        CONSTRAINT FK_Resenas_Doctores FOREIGN KEY (doctor_id) REFERENCES dbo.Doctores (ID),
        CONSTRAINT CK_Resenas_puntuacion CHECK (puntuacion BETWEEN 1 AND 5)
    );
END
GO

-- Fictional catalog only. No real people, licenses, phones, or emails.
IF NOT EXISTS (SELECT 1 FROM dbo.Doctores)
BEGIN
    INSERT INTO dbo.Doctores (nombre, especialidad, CML, celular, correo, imagen, activo, bio, rating, precio, avatar_emoji, duracion_min)
    VALUES
        (N'Elena Vargas',     N'Medicina General', N'CMP-10001', NULL, N'elena.vargas@exampleclinic.test',     NULL, 1, N'Médica general con enfoque en prevención y control de pacientes crónicos.', 4.80, 80.00,  N'🩺', 30),
        (N'Mateo Ríos',       N'Cardiología',      N'CMP-10002', NULL, N'mateo.rios@exampleclinic.test',       NULL, 1, N'Cardiólogo clínico. Evaluación de riesgo cardiovascular y seguimiento.',     4.90, 150.00, N'❤️', 30),
        (N'Lucía Paredes',    N'Pediatría',        N'CMP-10003', NULL, N'lucia.paredes@exampleclinic.test',    NULL, 1, N'Pediatra. Controles de crecimiento y consultas de niños y adolescentes.',  4.70, 110.00, N'👶', 30),
        (N'Andrés Quispe',    N'Traumatología',    N'CMP-10004', NULL, N'andres.quispe@exampleclinic.test',    NULL, 1, N'Traumatólogo. Lesiones deportivas y dolor musculoesquelético.',            4.60, 140.00, N'🦴', 30),
        (N'Camila Soto',      N'Dermatología',     N'CMP-10005', NULL, N'camila.soto@exampleclinic.test',      NULL, 1, N'Dermatóloga. Consulta de piel, cabello y uñas.',                           4.75, 120.00, N'✨', 30),
        (N'Hugo Navarro',     N'Neurología',       N'CMP-10006', NULL, N'hugo.navarro@exampleclinic.test',     NULL, 1, N'Neurólogo. Cefaleas, mareos y evaluación neurológica general.',            4.85, 160.00, N'🧠', 30),
        (N'Valeria Campos',   N'Ginecología',      N'CMP-10007', NULL, N'valeria.campos@exampleclinic.test',   NULL, 1, N'Ginecóloga. Controles preventivos y salud femenina.',                      4.88, 145.00, N'💊', 30),
        (N'Diego Salas',      N'Oftalmología',     N'CMP-10008', NULL, N'diego.salas@exampleclinic.test',      NULL, 1, N'Oftalmólogo. Control visual y evaluación de molestias oculares.',          4.65, 130.00, N'👁️', 30);
END
GO

IF NOT EXISTS (SELECT 1 FROM dbo.Horarios)
BEGIN
    DECLARE @dias TABLE (dia NVARCHAR(15) NOT NULL);
    INSERT INTO @dias (dia) VALUES (N'Lunes'), (N'Martes'), (N'Miércoles'), (N'Jueves'), (N'Viernes');

    DECLARE @horas TABLE (hora VARCHAR(5) NOT NULL, hora_fin VARCHAR(5) NOT NULL);
    INSERT INTO @horas (hora, hora_fin) VALUES
        ('08:00', '08:30'),
        ('08:30', '09:00'),
        ('09:00', '09:30'),
        ('09:30', '10:00'),
        ('10:00', '10:30'),
        ('10:30', '11:00'),
        ('11:00', '11:30'),
        ('11:30', '12:00');

    INSERT INTO dbo.Horarios (doctor_id, dia_semana, hora_inicio, hora_fin, activo)
    SELECT d.ID, dias.dia, horas.hora, horas.hora_fin, 1
    FROM dbo.Doctores d
    CROSS JOIN @dias dias
    CROSS JOIN @horas horas
    WHERE d.activo = 1;
END
GO

-- Demo doctor login for local/Docker testing. Password is documented in README.md.
IF NOT EXISTS (SELECT 1 FROM dbo.Usuarios WHERE correo = N'medico.demo@exampleclinic.test')
BEGIN
    DECLARE @elenaId INT = (
        SELECT TOP 1 ID FROM dbo.Doctores
        WHERE correo = N'elena.vargas@exampleclinic.test'
        ORDER BY ID
    );
    IF @elenaId IS NOT NULL
    BEGIN
        INSERT INTO dbo.Usuarios (nombre, apellido, correo, contrasena, DNI, FechaNacimiento, genero, rol, doctor_id)
        VALUES (
            N'Elena',
            N'Vargas',
            N'medico.demo@exampleclinic.test',
            N'$2a$12$7ApSvTjvcyn6gHs2jlrj/Oiff.lTLlQCw99u16Nw0lxljzG7ZJaBC',
            N'70000001',
            '1984-03-12',
            N'Femenino',
            N'medico',
            @elenaId
        );
    END
END
GO
