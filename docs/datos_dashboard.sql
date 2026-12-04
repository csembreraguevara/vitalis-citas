-- =====================================================================
-- Datos de demostración para el dashboard (Proyecto Final)
-- Genera citas en los turnos reales de cada médico activo, desde 4 semanas
-- atrás hasta 2 semanas adelante, con estados realistas:
--   pasadas: 72 % ATENDIDA, 13 % NO_ASISTIO, 15 % CANCELADA
--   futuras: 88 % CONFIRMADA, 12 % CANCELADA; cada paciente queda con 2 citas futuras como máximo (RN05)
-- Ocupa alrededor del 45 % de los turnos. Es idempotente en lo posible:
-- los pacientes se insertan con INSERT IGNORE (DNI único) y las citas
-- respetan el índice único de turno (uk_cita_slot).
-- Uso:  mysql -u root -p vitalis_citas < docs/datos_dashboard.sql
-- =====================================================================
USE vitalis_citas;

INSERT IGNORE INTO paciente (id_usuario, dni, nombres, apellidos, fecha_nacimiento, sexo, telefono, email, direccion) VALUES
  (NULL, '41236587', 'Rosa', 'Quispe Mamani', '1979-03-14', 'F', '987100201', 'rosa.quispe79@gmail.com', 'Av. Grau 812'),
  (NULL, '43871269', 'Jorge', 'Paredes Silva', '1985-09-02', 'M', '987100202', 'jorge.paredes85@gmail.com', 'Jr. Lima 455'),
  (NULL, '46592314', 'María', 'Flores Ramos', '1991-12-21', 'F', '987100203', 'maria.flores91@outlook.com', 'Calle Tacna 120'),
  (NULL, '70125836', 'Kevin', 'Huamán Torres', '2000-06-11', 'M', '987100204', 'kevin.huaman00@gmail.com', 'Urb. Santa Ana Mz B'),
  (NULL, '72369014', 'Valeria', 'Castro Núñez', '1998-01-30', 'F', '987100205', 'valeria.castro98@gmail.com', 'Av. Sánchez Cerro 1450'),
  (NULL, '44718253', 'Pedro', 'Sánchez Vega', '1972-08-19', 'M', '987100206', 'pedro.sanchez72@hotmail.com', 'Jr. Arequipa 233'),
  (NULL, '47853120', 'Lucía', 'Rojas Campos', '1988-04-07', 'F', '987100207', 'lucia.rojas88@gmail.com', 'Calle Libertad 78'),
  (NULL, '73021546', 'Diego', 'Morales Ortiz', '2003-10-25', 'M', '987100208', 'diego.morales03@gmail.com', 'Av. Loreto 560'),
  (NULL, '45236871', 'Carmen', 'Díaz Herrera', '1969-02-16', 'F', '987100209', 'carmen.diaz69@yahoo.com', 'Jr. Callao 341'),
  (NULL, '71458302', 'Luis', 'Gómez Rivera', '1995-07-03', 'M', '987100210', 'luis.gomez95@gmail.com', 'Urb. Miraflores C-14'),
  (NULL, '42587103', 'Ana', 'Vargas León', '1982-11-28', 'F', '987100211', 'ana.vargas82@gmail.com', 'Av. Bolognesi 902'),
  (NULL, '74125896', 'Miguel', 'Ruiz Chávez', '2008-05-15', 'M', '987100212', 'miguel.ruiz08@gmail.com', 'Calle Junín 67');

DROP PROCEDURE IF EXISTS generar_citas_demo;
DELIMITER //
CREATE PROCEDURE generar_citas_demo()
BEGIN
  DECLARE v_dia DATE;
  DECLARE v_fin DATE;
  DECLARE v_hoy DATE DEFAULT CURDATE();
  DECLARE v_recepcion BIGINT;
  DECLARE v_listo INT DEFAULT 0;
  DECLARE v_medico BIGINT;
  DECLARE v_inicio TIME;
  DECLARE v_hasta TIME;
  DECLARE v_dur INT;
  DECLARE v_hora TIME;
  DECLARE v_paciente BIGINT;
  DECLARE v_usuario_pac BIGINT;
  DECLARE v_azar DOUBLE;
  DECLARE v_estado VARCHAR(12);
  DECLARE v_canal VARCHAR(10);
  DECLARE cur CURSOR FOR
    SELECT h.id_medico, h.hora_inicio, h.hora_fin, e.duracion_cita_min
    FROM horario_medico h
    JOIN medico m ON m.id_medico = h.id_medico AND m.activo = 1
    JOIN especialidad e ON e.id_especialidad = m.id_especialidad
    WHERE h.activo = 1 AND h.dia_semana = WEEKDAY(v_dia) + 1;
  DECLARE CONTINUE HANDLER FOR NOT FOUND SET v_listo = 1;
  -- Si el turno ya está ocupado (índice único) se salta y se sigue con el siguiente.
  DECLARE CONTINUE HANDLER FOR 1062 BEGIN END;

  SELECT id_usuario INTO v_recepcion FROM usuario WHERE rol = 'RECEPCIONISTA' ORDER BY id_usuario LIMIT 1;
  SET v_dia = v_hoy - INTERVAL 28 DAY;
  SET v_fin = v_hoy + INTERVAL 14 DAY;

  WHILE v_dia <= v_fin DO
    SET v_listo = 0;
    OPEN cur;
    bloques: LOOP
      FETCH cur INTO v_medico, v_inicio, v_hasta, v_dur;
      IF v_listo = 1 THEN LEAVE bloques; END IF;
      SET v_hora = v_inicio;
      WHILE ADDTIME(v_hora, SEC_TO_TIME(v_dur * 60)) <= v_hasta DO
        -- Hoy solo se generan citas en horas que aún no pasaron.
        SET v_paciente = NULL;
        IF RAND() < 0.45 AND (v_dia <> v_hoy OR v_hora > CURTIME()) THEN
          -- RN05: para las fechas futuras solo se eligen pacientes con menos de 2 citas futuras activas,
          -- así nadie llega al tope de 3 y siempre se le puede reservar una cita más.
          SELECT p.id_paciente, p.id_usuario INTO v_paciente, v_usuario_pac FROM paciente p
          WHERE v_dia < v_hoy
             OR (SELECT COUNT(*) FROM cita c WHERE c.id_paciente = p.id_paciente
                   AND c.estado IN ('PENDIENTE', 'CONFIRMADA') AND c.fecha >= v_hoy) < 2
          ORDER BY RAND() LIMIT 1;
          -- Si ningún paciente califica, el SELECT dispara NOT FOUND: se restablece la marca del cursor y se salta el turno.
          SET v_listo = 0;
        END IF;
        IF v_paciente IS NOT NULL THEN
          SET v_azar = RAND();
          IF v_dia < v_hoy THEN
            SET v_estado = IF(v_azar < 0.72, 'ATENDIDA', IF(v_azar < 0.85, 'NO_ASISTIO', 'CANCELADA'));
          ELSE
            SET v_estado = IF(v_azar < 0.88, 'CONFIRMADA', 'CANCELADA');
          END IF;
          SET v_canal = IF(RAND() < 0.58, 'PORTAL', 'RECEPCION');
          INSERT INTO cita (id_paciente, id_medico, fecha, hora, estado, canal, motivo, motivo_cancelacion, registrado_por, fecha_registro)
          VALUES (v_paciente, v_medico, v_dia, v_hora, v_estado, v_canal,
                  ELT(1 + FLOOR(RAND() * 5), 'Control', 'Dolor de cabeza', 'Chequeo anual', 'Fiebre', 'Seguimiento de tratamiento'),
                  IF(v_estado = 'CANCELADA', 'El paciente no puede asistir', NULL),
                  IF(v_canal = 'PORTAL' AND v_usuario_pac IS NOT NULL, v_usuario_pac, v_recepcion),
                  TIMESTAMP(v_dia - INTERVAL (1 + FLOOR(RAND() * 10)) DAY, '09:00:00'));
        END IF;
        SET v_hora = ADDTIME(v_hora, SEC_TO_TIME(v_dur * 60));
      END WHILE;
    END LOOP;
    CLOSE cur;
    SET v_dia = v_dia + INTERVAL 1 DAY;
  END WHILE;
END //
DELIMITER ;

CALL generar_citas_demo();
DROP PROCEDURE generar_citas_demo;

SELECT estado, COUNT(*) AS citas FROM cita GROUP BY estado ORDER BY estado;
