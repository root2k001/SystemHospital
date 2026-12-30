/* ============================================================
   LuMed - AGENDAR CITA WIZARD
   js/agendarCita.js
   ============================================================ */

'use strict';

var ESP_META = {
    'Medicina General': { emoji: '\uD83E\uDE7A', color: '#0284C7' },
    'Cardiolog\u00EDa':       { emoji: '\u2764\uFE0F', color: '#EF4444' },
    'Pediatr\u00EDa':         { emoji: '\uD83D\uDC76', color: '#F59E0B' },
    'Traumatolog\u00EDa':     { emoji: '\uD83E\uDDB4', color: '#8B5CF6' },
    'Dermatolog\u00EDa':      { emoji: '\u2728',       color: '#EC4899' },
    'Neurolog\u00EDa':        { emoji: '\uD83E\uDDE0', color: '#6366F1' },
    'Ginecolog\u00EDa':       { emoji: '\uD83D\uDC8A', color: '#10B981' },
    'Oftalmolog\u00EDa':      { emoji: '\uD83D\uDC41\uFE0F', color: '#22D3EE' }
};

var ESPECIALIDADES      = [];
var DOCTORES_ACTUALES   = [];
var LIMA_TZ = 'America/Lima';

var STATE = {
    currentStep: 1,
    totalSteps: 5,
    tipoReserva: null,
    pacienteSeleccionado: null,
    especialidadSeleccionada: null,
    doctorSeleccionado: null,
    fechaSeleccionada: null,
    horaSeleccionada: null,
    metodoPago: null,
    motivo: '',
    codigoReserva: null,
    subtotal: null,
    igv: null,
    total: null,
    estadoPago: null,
    weekOffset: 0,
    ocupados: []
};

function limaTodayYmd() {
    return new Intl.DateTimeFormat('en-CA', {
        timeZone: LIMA_TZ,
        year: 'numeric',
        month: '2-digit',
        day: '2-digit'
    }).format(new Date());
}

function limaNowHm() {
    var parts = new Intl.DateTimeFormat('en-GB', {
        timeZone: LIMA_TZ,
        hour: '2-digit',
        minute: '2-digit',
        hourCycle: 'h23'
    }).formatToParts(new Date());
    var hour = '00';
    var minute = '00';
    parts.forEach(function(p) {
        if (p.type === 'hour') hour = p.value;
        if (p.type === 'minute') minute = p.value;
    });
    return hour + ':' + minute;
}

function addDaysYmd(ymd, days) {
    var bits = ymd.split('-');
    var utc = Date.UTC(Number(bits[0]), Number(bits[1]) - 1, Number(bits[2]) + days, 17, 0, 0);
    return new Intl.DateTimeFormat('en-CA', {
        timeZone: LIMA_TZ,
        year: 'numeric',
        month: '2-digit',
        day: '2-digit'
    }).format(new Date(utc));
}

function limaDateFromYmd(ymd) {
    var bits = ymd.split('-');
    return new Date(Date.UTC(Number(bits[0]), Number(bits[1]) - 1, Number(bits[2]), 17, 0, 0));
}

function formatDate(ymd) {
    return limaDateFromYmd(ymd).toLocaleDateString('es-PE', {
        weekday: 'long', day: '2-digit', month: 'long', year: 'numeric', timeZone: LIMA_TZ
    });
}

function formatDateShort(ymd) {
    return limaDateFromYmd(ymd).toLocaleDateString('es-PE', {
        day: '2-digit', month: '2-digit', year: 'numeric', timeZone: LIMA_TZ
    });
}

function getDayName(ymd) {
    var name = limaDateFromYmd(ymd).toLocaleDateString('es-PE', { weekday: 'long', timeZone: LIMA_TZ });
    return name.charAt(0).toUpperCase() + name.slice(1);
}

function capitalizeFirst(str) {
    if (!str) return '';
    return str.charAt(0).toUpperCase() + str.slice(1);
}

function getWeekDates(offset) {
    if (typeof offset === 'undefined') offset = 0;
    var start = addDaysYmd(limaTodayYmd(), offset * 7);
    var dates = [];
    for (var i = 0; i < 7; i++) {
        dates.push(addDaysYmd(start, i));
    }
    return dates;
}

function slotEsPasado(ymd, hora) {
    var today = limaTodayYmd();
    if (ymd < today) return true;
    if (ymd > today) return false;
    return hora <= limaNowHm();
}

function updateStepper() {
    var steps = document.querySelectorAll('.stepper-step');
    steps.forEach(function(step, idx) {
        var num = idx + 1;
        var circle = step.querySelector('.step-circle');
        step.classList.remove('active', 'done');
        circle.classList.remove('active', 'done');
        if (num < STATE.currentStep) {
            step.classList.add('done');
            circle.classList.add('done');
        } else if (num === STATE.currentStep) {
            step.classList.add('active');
            circle.classList.add('active');
        }
    });

    var progressLine = document.getElementById('stepper-progress-line');
    if (progressLine) {
        var progressPct = ((STATE.currentStep - 1) / (STATE.totalSteps - 1)) * 100;
        progressLine.style.width = progressPct + '%';
    }
}

function goToStep(step, direction) {
    if (direction === undefined) direction = 'forward';
    var current = document.querySelector('.step-panel.active');
    if (current) current.classList.remove('active', 'slide-back');

    var next = document.getElementById('step-' + step);
    if (next) {
        if (direction === 'back') next.classList.add('slide-back');
        next.classList.add('active');
    }
    STATE.currentStep = step;
    updateStepper();

    var btnPrev = document.getElementById('btn-prev');
    var btnNext = document.getElementById('btn-next');
    if (btnPrev) btnPrev.style.display = step > 1 && step < 5 ? 'inline-flex' : 'none';
    if (btnNext) {
        if (step < 4) {
            btnNext.style.display = 'inline-flex';
            btnNext.textContent = step === 3 ? 'Continuar a Confirmaci\u00F3n >' : 'Continuar >';
        } else {
            btnNext.style.display = 'none';
        }
    }

    var wizardCard = document.querySelector('.wizard-card');
    if (wizardCard && wizardCard.scrollIntoView) {
        wizardCard.scrollIntoView({ behavior: 'smooth', block: 'start' });
    }
}

function nextStep() {
    if (STATE.currentStep === 1) {
        avanzarPaso1();
        return;
    }
    if (!validateStep(STATE.currentStep)) return;
    if (STATE.currentStep < STATE.totalSteps) goToStep(STATE.currentStep + 1);
}

function avanzarPaso1() {
    if (!validateStep(1)) return;
    if (!motivoConsultaValido()) return;
    guardarDatosClinicosOpcionales().then(function(ok) {
        if (ok) goToStep(2);
    });
}

function prevStep() {
    if (STATE.currentStep > 1) goToStep(STATE.currentStep - 1, 'back');
}

function validateStep(step) {
    switch(step) {
        case 1:
            if (!STATE.tipoReserva) {
                showWizardNotify('!', 'Selecci\u00F3n requerida', 'Por favor selecciona para qui\u00E9n es la cita: para ti o para un familiar.');
                return false;
            }
            if (STATE.tipoReserva === 'familiar' && !STATE.pacienteSeleccionado) {
                showWizardNotify('\uD83D\uDC65', 'Selecciona un paciente', 'Por favor selecciona el familiar o conocido para quien es la cita.');
                return false;
            }
            if (!motivoConsultaValido()) {
                return false;
            }
            return true;
        case 2:
            if (!STATE.especialidadSeleccionada) {
                showWizardNotify('\uD83C\uDFE5', 'Especialidad requerida', 'Por favor selecciona la especialidad m\u00E9dica que necesitas.');
                return false;
            }
            return true;
        case 3:
            if (!STATE.doctorSeleccionado) {
                showWizardNotify('\uD83D\uDC68\u200D\u2695\uFE0F', 'M\u00E9dico requerido', 'Por favor selecciona un m\u00E9dico de la lista.');
                return false;
            }
            if (!STATE.fechaSeleccionada || !STATE.horaSeleccionada) {
                showWizardNotify('\uD83D\uDCC5', 'Horario requerido', 'Por favor selecciona una fecha y hora disponible para tu cita.');
                return false;
            }
            return true;
        default: return true;
    }
}

function selectTipo(tipo) {
    STATE.tipoReserva = tipo;
    document.querySelectorAll('.patient-type-card').forEach(function(c) { c.classList.remove('selected'); });
    var card = document.getElementById('card-' + tipo);
    if (card) card.classList.add('selected');

    var familiarSel = document.getElementById('familiar-selector');
    if (tipo === 'familiar') {
        if (familiarSel) familiarSel.classList.add('show');
        renderPacientesList();
        STATE.pacienteSeleccionado = null;
        mostrarMotivoPaso1(true);
        prellenarMotivo('');
        mostrarFormularioClinico(false);
    } else {
        if (familiarSel) familiarSel.classList.remove('show');
        STATE.pacienteSeleccionado = null;
        mostrarMotivoPaso1(true);
        prellenarMotivo('');
        mostrarFormularioClinico(faltanDatosClinicosTitular());
    }
}

function mostrarMotivoPaso1(visible) {
    var bloque = document.getElementById('motivo-paso1');
    if (bloque) bloque.hidden = !visible;
}

function prellenarMotivo(valor) {
    var campo = document.getElementById('motivo-consulta');
    if (!campo) return;
    campo.value = valor || '';
    STATE.motivo = campo.value.trim();
}

function faltanDatosClinicosTitular() {
    var usuario = window.LUMED_USUARIO || {};
    return !String(usuario.peso || '').trim()
        || !String(usuario.altura || '').trim()
        || !String(usuario.tipoDeSangre || '').trim();
}

function mostrarFormularioClinico(visible) {
    var bloque = document.getElementById('clinical-optional');
    if (!bloque) return;
    bloque.hidden = !visible;
    if (!visible) return;
    var usuario = window.LUMED_USUARIO || {};
    var peso = document.getElementById('clinico-peso');
    var altura = document.getElementById('clinico-altura');
    var sangre = document.getElementById('clinico-sangre');
    if (peso) peso.value = usuario.peso || '';
    if (altura) altura.value = usuario.altura || '';
    if (sangre) sangre.value = usuario.tipoDeSangre || '';
}

function guardarDatosClinicosOpcionales() {
    if (STATE.tipoReserva !== 'titular' || !faltanDatosClinicosTitular()) {
        return Promise.resolve(true);
    }
    var peso = document.getElementById('clinico-peso');
    var altura = document.getElementById('clinico-altura');
    var sangre = document.getElementById('clinico-sangre');
    var pesoVal = peso ? peso.value.trim() : '';
    var alturaVal = altura ? altura.value.trim() : '';
    var sangreVal = sangre ? sangre.value.trim() : '';
    if (!pesoVal && !alturaVal && !sangreVal) {
        return Promise.resolve(true);
    }
    return fetch('GestionUsuarioServlet', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({
            accion: 'actualizarDatosClinicos',
            peso: pesoVal,
            altura: alturaVal,
            tipoSangre: sangreVal
        })
    })
        .then(function(res) { return res.json().then(function(data) { return { ok: res.ok, data: data }; }); })
        .then(function(result) {
            var data = result.data || {};
            if (!result.ok || !data.status) {
                showWizardNotify('\u26A0\uFE0F', 'Datos cl\u00EDnicos', data.mensaje || 'No se pudieron guardar los datos cl\u00EDnicos.');
                return false;
            }
            window.LUMED_USUARIO = window.LUMED_USUARIO || {};
            window.LUMED_USUARIO.peso = data.peso != null ? data.peso : pesoVal;
            window.LUMED_USUARIO.altura = data.altura != null ? data.altura : alturaVal;
            window.LUMED_USUARIO.tipoDeSangre = data.tipoDeSangre != null ? data.tipoDeSangre : sangreVal;
            return true;
        })
        .catch(function() {
            showWizardNotify('\u26A0\uFE0F', 'Error de conexi\u00F3n', 'No se pudieron guardar los datos cl\u00EDnicos.');
            return false;
        });
}

function cargarPacientesFamiliares() {
    fetch('GestionPacientesServlet?accion=pacientes')
        .then(function(res) {
            if (!res.ok) throw new Error('HTTP ' + res.status);
            return res.json();
        })
        .then(function(data) {
            window.LUMED_PACIENTES = Array.isArray(data) ? data : [];
            var familiares = window.LUMED_PACIENTES.filter(function(p) {
                return (p.parentesco || '').toLowerCase() !== 'titular';
            });
            var badge = document.getElementById('familiares-count');
            if (badge) badge.textContent = familiares.length + ' paciente(s) registrado(s)';
            if (STATE.tipoReserva === 'familiar') renderPacientesList();
        })
        .catch(function() {
            window.LUMED_PACIENTES = [];
        });
}

function renderPacientesList() {
    var list = document.getElementById('pacientes-list');
    if (!list) return;

    var rawPacientes = window.LUMED_PACIENTES || [];
    var pacientes = rawPacientes.filter(function(p) {
        return (p.parentesco || '').toLowerCase() !== 'titular';
    });

    list.replaceChildren();

    if (pacientes.length === 0) {
        var empty = document.createElement('div');
        empty.className = 'no-pacientes floatUp';
        var msg = document.createElement('p');
        msg.style.color = '#64748B';
        msg.style.marginBottom = '1rem';
        msg.textContent = 'No tienes pacientes registrados aún.';
        var link = document.createElement('a');
        link.href = 'GestionPacientes.jsp';
        link.className = 'btn-primary';
        link.style.cssText = 'text-decoration:none;display:inline-block;padding:8px 16px;font-size:0.875rem;';
        link.textContent = 'Ir a Gestión de Pacientes';
        empty.appendChild(msg);
        empty.appendChild(link);
        list.appendChild(empty);
        return;
    }

    pacientes.forEach(function(p, idx) {
        var initials = ((p.nombre || ' ').charAt(0) + (p.apellidoPat || ' ').charAt(0)).toUpperCase();
        var item = document.createElement('div');
        item.className = 'paciente-item';
        item.setAttribute('data-idx', idx);

        var avatar = document.createElement('div');
        avatar.className = 'paciente-avatar';
        avatar.textContent = initials;

        var info = document.createElement('div');
        info.className = 'paciente-info';
        var name = document.createElement('div');
        name.className = 'pac-name';
        name.textContent = ((p.nombre || '') + ' ' + (p.apellidoPat || '') + ' ' + (p.apellidoMat || '')).trim();
        var meta = document.createElement('div');
        meta.className = 'pac-meta';
        meta.textContent = (p.parentesco || 'Familiar') + ' - DNI: ' + (p.DNI || p.dni || '-');
        info.appendChild(name);
        info.appendChild(meta);

        item.appendChild(avatar);
        item.appendChild(info);
        item.addEventListener('click', function() { selectPaciente(p, item); });
        list.appendChild(item);
    });
}

function selectPaciente(paciente, el) {
    document.querySelectorAll('.paciente-item').forEach(function(i) { i.classList.remove('selected'); });
    el.classList.add('selected');
    STATE.pacienteSeleccionado = paciente;
    mostrarMotivoPaso1(true);
    prellenarMotivo(paciente.motivo || paciente.Motivo_consulta || '');
}

function cargarEspecialidades() {
    var grid = document.getElementById('specialty-grid');
    if (!grid) return;
    grid.textContent = '';
    var loading = document.createElement('p');
    loading.style.cssText = 'text-align:center;color:var(--text-muted);padding:24px;';
    loading.textContent = 'Cargando especialidades...';
    grid.appendChild(loading);

    fetch('CitasServlet?accion=especialidades')
        .then(function(res) {
            if (!res.ok) throw new Error('HTTP ' + res.status);
            return res.json();
        })
        .then(function(data) {
            ESPECIALIDADES = [];
            data.forEach(function(nombre) {
                var meta = ESP_META[nombre] || { emoji: '\uD83C\uDFE5', color: '#0284C7' };
                ESPECIALIDADES.push({ id: nombre, label: nombre, emoji: meta.emoji, color: meta.color });
            });
            renderEspecialidades();
        })
        .catch(function() {
            grid.textContent = '';
            var err = document.createElement('p');
            err.style.cssText = 'color:#ef4444;text-align:center;padding:24px;';
            err.textContent = 'Error al cargar especialidades. Recarga la página.';
            grid.appendChild(err);
        });
}

function renderEspecialidades() {
    var grid = document.getElementById('specialty-grid');
    if (!grid) return;
    grid.replaceChildren();

    if (ESPECIALIDADES.length === 0) {
        var empty = document.createElement('p');
        empty.style.cssText = 'text-align:center;color:var(--text-muted);padding:24px;';
        empty.textContent = 'No hay especialidades disponibles.';
        grid.appendChild(empty);
        return;
    }

    ESPECIALIDADES.forEach(function(esp) {
        var card = document.createElement('div');
        card.className = 'specialty-card';
        card.id = 'esp-' + String(esp.id).replace(/\s/g, '_');

        var icon = document.createElement('div');
        icon.className = 'specialty-icon';
        icon.style.background = esp.color + '18';
        icon.textContent = esp.emoji;

        var title = document.createElement('h4');
        title.textContent = esp.label;

        var hint = document.createElement('span');
        hint.className = 'doc-count';
        hint.textContent = 'Ver médicos';

        card.appendChild(icon);
        card.appendChild(title);
        card.appendChild(hint);
        card.addEventListener('click', function() { selectEspecialidad(esp.id, card); });
        grid.appendChild(card);
    });
}

function selectEspecialidad(id, card) {
    document.querySelectorAll('.specialty-card').forEach(function(c) { c.classList.remove('selected'); });
    card.classList.add('selected');
    STATE.especialidadSeleccionada = id;
    STATE.doctorSeleccionado = null;
    STATE.fechaSeleccionada = null;
    STATE.horaSeleccionada = null;
    cargarDoctores(id);
}

function cargarDoctores(especialidad) {
    var list = document.getElementById('doctors-list');
    if (!list) return;
    list.textContent = 'Cargando médicos...';

    fetch('CitasServlet?accion=doctores&especialidad=' + encodeURIComponent(especialidad))
        .then(function(res) {
            if (!res.ok) throw new Error('HTTP ' + res.status);
            return res.json();
        })
        .then(function(data) {
            DOCTORES_ACTUALES = Array.isArray(data) ? data : [];
            renderDoctors();
        })
        .catch(function() {
            list.textContent = 'Error al cargar médicos. Intenta de nuevo.';
        });
}

function renderDoctors() {
    var list = document.getElementById('doctors-list');
    if (!list) return;
    list.replaceChildren();

    var labelEl = document.getElementById('doctors-specialty-label');
    if (labelEl) labelEl.textContent = STATE.especialidadSeleccionada ? '- ' + STATE.especialidadSeleccionada : '';

    if (DOCTORES_ACTUALES.length === 0) {
        var empty = document.createElement('p');
        empty.className = 'text-muted';
        empty.style.cssText = 'text-align:center;padding:24px;';
        empty.textContent = 'No hay médicos disponibles para esta especialidad.';
        list.appendChild(empty);
        return;
    }

    DOCTORES_ACTUALES.forEach(function(doc) {
        var starsCount = Math.round(doc.rating);
        var starsStr = '';
        for (var j = 0; j < starsCount; j++) starsStr += '\u2605';

        var card = document.createElement('div');
        card.className = 'doctor-card';
        card.id = 'doc-card-' + doc.id;

        var avatar = document.createElement('div');
        avatar.className = 'doctor-avatar';
        avatar.textContent = doc.avatarEmoji || '\uD83D\uDC68\u200D\u2695\uFE0F';

        var info = document.createElement('div');
        info.className = 'doctor-info';
        var name = document.createElement('div');
        name.className = 'doctor-name';
        name.textContent = doc.nombre || '';
        var specialty = document.createElement('div');
        specialty.className = 'doctor-specialty';
        specialty.textContent = doc.especialidad || '';
        var meta = document.createElement('div');
        meta.className = 'doctor-meta';
        var rating = document.createElement('span');
        rating.className = 'doctor-rating';
        rating.textContent = starsStr + ' ' + doc.rating;
        var duration = document.createElement('span');
        duration.className = 'doctor-duration';
        duration.textContent = '- ' + (doc.duracion || 20) + ' min';
        meta.appendChild(rating);
        meta.appendChild(duration);
        var bio = document.createElement('div');
        bio.style.cssText = 'font-size:0.72rem;color:var(--text-muted);margin-top:4px;';
        bio.textContent = doc.bio || '';
        info.appendChild(name);
        info.appendChild(specialty);
        info.appendChild(meta);
        info.appendChild(bio);

        var price = document.createElement('div');
        price.className = 'doctor-price';
        price.textContent = 'S/ ' + doc.precio;

        card.appendChild(avatar);
        card.appendChild(info);
        card.appendChild(price);
        card.addEventListener('click', function() { selectDoctor(doc, card); });
        list.appendChild(card);
    });
}

function selectDoctor(doc, card) {
    document.querySelectorAll('.doctor-card').forEach(function(c) { c.classList.remove('selected'); });
    card.classList.add('selected');
    STATE.doctorSeleccionado = doc;
    STATE.doctorSeleccionado.horarios = {};
    STATE.fechaSeleccionada = null;
    STATE.horaSeleccionada = null;
    STATE.weekOffset = 0;
    cargarHorarios(doc.id);
}

function cargarHorarios(doctorId) {
    var slotsGrid = document.getElementById('slots-grid');
    if (slotsGrid) slotsGrid.textContent = 'Cargando horarios...';

    fetch('CitasServlet?accion=horarios&doctorId=' + doctorId)
        .then(function(res) {
            if (!res.ok) throw new Error('HTTP ' + res.status);
            return res.json();
        })
        .then(function(horarios) {
            if (STATE.doctorSeleccionado && STATE.doctorSeleccionado.id === doctorId) {
                STATE.doctorSeleccionado.horarios = horarios;
                renderCalendar();
            }
        })
        .catch(function() {
            if (slotsGrid) slotsGrid.textContent = 'Error al cargar horarios.';
        });
}

function renderCalendar() {
    var wrapper = document.getElementById('calendar-wrapper');
    var noDoc = document.getElementById('no-doctor-selected');
    if (!wrapper || !noDoc) return;

    if (!STATE.doctorSeleccionado) {
        wrapper.style.display = 'none';
        noDoc.style.display = 'flex';
        return;
    }
    wrapper.style.display = 'flex';
    noDoc.style.display = 'none';

    var weekDates = getWeekDates(STATE.weekOffset);
    var weekLabel = document.getElementById('week-label');
    if (weekLabel) {
        weekLabel.textContent = formatDateShort(weekDates[0]) + ' - ' + formatDateShort(weekDates[6]);
    }

    var daysTabs = document.getElementById('days-tabs');
    daysTabs.replaceChildren();

    var docHorarios = STATE.doctorSeleccionado.horarios || {};
    var firstAvailableTab = null;
    var today = limaTodayYmd();

    weekDates.forEach(function(ymd) {
        if (ymd < today) return;
        var dayName = getDayName(ymd);
        if (!docHorarios[dayName]) return;

        var tab = document.createElement('div');
        tab.className = 'day-tab';
        tab.setAttribute('data-day', dayName);
        tab.setAttribute('data-date', ymd);
        var nameSpan = document.createElement('span');
        nameSpan.className = 'day-name';
        nameSpan.textContent = dayName.substring(0, 3);
        var numSpan = document.createElement('span');
        numSpan.className = 'day-num';
        numSpan.textContent = String(Number(ymd.split('-')[2]));
        tab.appendChild(nameSpan);
        tab.appendChild(numSpan);
        tab.addEventListener('click', function() { selectDayTab(tab, dayName, ymd); });
        daysTabs.appendChild(tab);
        if (!firstAvailableTab) firstAvailableTab = { tab: tab, dayName: dayName, ymd: ymd };
    });

    if (!daysTabs.children.length) {
        var empty = document.createElement('p');
        empty.className = 'text-muted';
        empty.style.cssText = 'font-size:0.8rem;padding:8px;';
        empty.textContent = 'No hay días disponibles esta semana.';
        daysTabs.appendChild(empty);
        document.getElementById('slots-grid').replaceChildren();
    } else if (firstAvailableTab) {
        selectDayTab(firstAvailableTab.tab, firstAvailableTab.dayName, firstAvailableTab.ymd);
    }
}

function selectDayTab(tab, dayName, ymd) {
    document.querySelectorAll('.day-tab').forEach(function(t) { t.classList.remove('active'); });
    tab.classList.add('active');
    STATE.horaSeleccionada = null;
    STATE.fechaSeleccionada = ymd;
    renderSlots(dayName, ymd);
}

function renderSlots(dayName, ymd) {
    var grid = document.getElementById('slots-grid');
    if (!grid || !STATE.doctorSeleccionado) return;
    grid.textContent = 'Cargando horarios ocupados...';

    var horas = STATE.doctorSeleccionado.horarios[dayName] || [];
    fetch('CitasServlet?accion=ocupados&doctorId=' + STATE.doctorSeleccionado.id + '&fecha=' + encodeURIComponent(ymd))
        .then(function(res) {
            if (!res.ok) throw new Error('HTTP ' + res.status);
            return res.json();
        })
        .then(function(ocupados) {
            STATE.ocupados = Array.isArray(ocupados) ? ocupados : [];
            pintarSlots(grid, horas, ymd);
        })
        .catch(function() {
            grid.textContent = 'No se pudieron cargar los horarios ocupados.';
        });
}

function pintarSlots(grid, horas, ymd) {
    grid.replaceChildren();
    if (horas.length === 0) {
        var empty = document.createElement('div');
        empty.className = 'no-slots';
        empty.textContent = 'Sin horarios este día.';
        grid.appendChild(empty);
        return;
    }

    horas.forEach(function(hora) {
        var occupied = STATE.ocupados.indexOf(hora) !== -1 || slotEsPasado(ymd, hora);
        var btn = document.createElement('button');
        btn.type = 'button';
        btn.className = 'slot-btn' + (occupied ? ' occupied' : '');
        btn.textContent = hora;
        btn.disabled = occupied;
        if (!occupied) {
            btn.addEventListener('click', function() {
                document.querySelectorAll('.slot-btn').forEach(function(b) { b.classList.remove('selected'); });
                btn.classList.add('selected');
                STATE.horaSeleccionada = hora;
            });
        }
        grid.appendChild(btn);
    });
}

function changeWeek(dir) {
    var newOffset = STATE.weekOffset + dir;
    if (newOffset < 0) return;
    STATE.weekOffset = newOffset;
    STATE.fechaSeleccionada = null;
    STATE.horaSeleccionada = null;
    renderCalendar();
}

function renderConfirmation() {
    var esp = null;
    for (var i = 0; i < ESPECIALIDADES.length; i++) {
        if (ESPECIALIDADES[i].id === STATE.especialidadSeleccionada) {
            esp = ESPECIALIDADES[i];
            break;
        }
    }
    var doc = STATE.doctorSeleccionado;
    var usuario = window.LUMED_USUARIO || {};

    var pacNombre;
    if (STATE.tipoReserva === 'titular') {
        pacNombre = (usuario.nombre || '') + ' ' + (usuario.apellido || '');
    } else {
        var p = STATE.pacienteSeleccionado || {};
        pacNombre = (p.nombre || '') + ' ' + (p.apellidoPat || '') + ' ' + (p.apellidoMat || '');
    }

    var fechaFmt = STATE.fechaSeleccionada ? formatDate(STATE.fechaSeleccionada) : '\u2014';
    var precio = doc ? Number(doc.precio) : 0;
    var igv = Math.round(precio * 0.18 * 100) / 100;
    var total = precio + igv;

    var summaryData = [
        { icon: '\uD83C\uDFE5', label: 'Tipo de Atenci\u00F3n', value: STATE.tipoReserva === 'titular' ? 'Para el Titular' : 'Para Familiar/Conocido' },
        { icon: '\uD83D\uDC64', label: 'Paciente', value: pacNombre.trim() || '\u2014' },
        { icon: '\uD83E\uDE7A', label: 'Especialidad', value: (esp ? esp.label : '\u2014') },
        { icon: '\uD83D\uDC68\u200D\u2695\uFE0F', label: 'M\u00E9dico', value: (doc ? doc.nombre : '\u2014') },
        { icon: '\uD83D\uDCC5', label: 'Fecha', value: capitalizeFirst(fechaFmt) },
        { icon: '\uD83D\uDD50', label: 'Hora', value: STATE.horaSeleccionada || '\u2014' },
        { icon: '\u23F1\uFE0F', label: 'Duraci\u00F3n estimada', value: doc ? doc.duracion + ' minutos' : '\u2014' }
    ];

    var summaryContainer = document.getElementById('confirmation-summary-rows');
    if (summaryContainer) {
        summaryContainer.replaceChildren();
        summaryData.forEach(function(row) {
            var wrap = document.createElement('div');
            wrap.className = 'summary-row';
            var icon = document.createElement('div');
            icon.className = 'summary-icon';
            icon.textContent = row.icon;
            var content = document.createElement('div');
            content.className = 'summary-content';
            var label = document.createElement('div');
            label.className = 'summary-label';
            label.textContent = row.label;
            var value = document.createElement('div');
            value.className = 'summary-value';
            value.textContent = row.value;
            content.appendChild(label);
            content.appendChild(value);
            wrap.appendChild(icon);
            wrap.appendChild(content);
            summaryContainer.appendChild(wrap);
        });
    }

    var priceDisplay = document.getElementById('price-amount');
    if (priceDisplay) {
        priceDisplay.replaceChildren();
        var currency = document.createElement('span');
        currency.className = 'currency';
        currency.textContent = 'S/. ';
        priceDisplay.appendChild(currency);
        priceDisplay.appendChild(document.createTextNode(total.toFixed(2)));
    }
    var priceDetail = document.getElementById('price-detail');
    if (priceDetail) priceDetail.textContent = 'Consulta S/. ' + precio.toFixed(2) + ' + IGV S/. ' + igv.toFixed(2);
}

function motivoConsultaValido() {
    var campo = document.getElementById('motivo-consulta');
    var motivo = campo ? campo.value.trim() : (STATE.motivo || '');
    STATE.motivo = motivo;
    if (!motivo) {
        showWizardNotify('\u26A0\uFE0F', 'Motivo requerido', 'El motivo de consulta es obligatorio.');
        if (campo) campo.focus();
        return false;
    }
    if (motivo.length > 250) {
        showWizardNotify('\u26A0\uFE0F', 'Motivo demasiado largo', 'El motivo de consulta no puede superar los 250 caracteres.');
        return false;
    }
    return true;
}

function pagarAhora() {
    if (!STATE.motivo) {
        showWizardNotify('\u26A0\uFE0F', 'Motivo requerido', 'El motivo de consulta es obligatorio.');
        goToStep(1, 'back');
        return;
    }
    STATE.metodoPago = 'inmediato';
    processReservation();
}

function pagarDia() {
    if (!STATE.motivo) {
        showWizardNotify('\u26A0\uFE0F', 'Motivo requerido', 'El motivo de consulta es obligatorio.');
        goToStep(1, 'back');
        return;
    }
    STATE.metodoPago = 'presencial';
    processReservation();
}

function processReservation() {
    var doc = STATE.doctorSeleccionado;
    var dateStr = STATE.fechaSeleccionada || '';

    var btnNow   = document.getElementById('btn-pay-now');
    var btnLater = document.getElementById('btn-pay-later');
    if (btnNow)   { btnNow.disabled = true;   btnNow.textContent   = 'Procesando...'; }
    if (btnLater) { btnLater.disabled = true;  btnLater.textContent = 'Procesando...'; }

    var payload = {
        accion:        'reservar',
        tipoReserva:   STATE.tipoReserva   || 'titular',
        doctorId:      doc ? doc.id         : 0,
        fecha:         dateStr,
        hora:          STATE.horaSeleccionada || '',
        motivo:        STATE.motivo || '',
        metodoPago:    STATE.metodoPago    || 'presencial',
        pacienteId:    STATE.pacienteSeleccionado ? (STATE.pacienteSeleccionado.id || 0) : 0
    };

    fetch('CitasServlet', {
        method:  'POST',
        headers: { 'Content-Type': 'application/json' },
        body:    JSON.stringify(payload)
    })
    .then(function(res) { return res.json().then(function(data) { return { ok: res.ok, status: res.status, data: data }; }); })
    .then(function(result) {
        if (btnNow)   { btnNow.disabled   = false; btnNow.innerHTML   = 'Pagar ahora (simulaci\u00F3n)'; }
        if (btnLater) { btnLater.disabled  = false; btnLater.innerHTML = 'Pagar el d\u00EDa de la cita'; }

        var data = result.data || {};
        if (data.estado) {
            if (data.codigoReserva) STATE.codigoReserva = data.codigoReserva;
            STATE.subtotal = data.subtotal;
            STATE.igv = data.igv;
            STATE.total = data.total;
            STATE.estadoPago = data.estadoPago;
            renderSuccess();
            goToStep(5);
            if (STATE.metodoPago === 'inmediato') {
                setTimeout(function() { openInvoice(); }, 700);
            }
        } else {
            showWizardNotify('\u26A0\uFE0F', 'No se pudo confirmar', data.mensaje || 'Ocurri\u00F3 un error al registrar tu cita.');
        }
    })
    .catch(function() {
        if (btnNow)   { btnNow.disabled   = false; btnNow.innerHTML   = 'Pagar ahora (simulaci\u00F3n)'; }
        if (btnLater) { btnLater.disabled  = false; btnLater.innerHTML = 'Pagar el d\u00EDa de la cita'; }
        showWizardNotify('\u26A0\uFE0F', 'Error de conexi\u00F3n', 'No se pudo conectar con el servidor. Verifica tu conexi\u00F3n.');
    });
}

function renderSuccess() {
    var doc = STATE.doctorSeleccionado;

    var codeEl = document.getElementById('success-code-val');
    if (codeEl) codeEl.textContent = STATE.codigoReserva;

    var detailDoc   = document.getElementById('success-doc');
    var detailFecha = document.getElementById('success-fecha');
    var detailHora  = document.getElementById('success-hora');
    var detailPago  = document.getElementById('success-pago');

    if (detailDoc)   detailDoc.textContent   = doc ? doc.nombre : '\u2014';
    if (detailFecha) detailFecha.textContent = STATE.fechaSeleccionada ? formatDateShort(STATE.fechaSeleccionada) : '\u2014';
    if (detailHora)  detailHora.textContent  = STATE.horaSeleccionada || '\u2014';
    if (detailPago) {
        if (STATE.metodoPago === 'inmediato') {
            detailPago.textContent = STATE.estadoPago || 'Pagado (simulado)';
            detailPago.style.color = 'var(--success)';
        } else {
            detailPago.textContent = STATE.estadoPago || 'Pendiente';
            detailPago.style.color = 'var(--warning)';
        }
    }

    var btnFactura = document.getElementById('btn-ver-factura');
    if (btnFactura) {
        btnFactura.style.display = STATE.metodoPago === 'inmediato' ? 'inline-flex' : 'none';
    }
}

function openInvoice() {
    renderInvoice();
    var overlay = document.getElementById('invoice-overlay');
    if (overlay) overlay.classList.add('open');
}

function closeInvoice() {
    var overlay = document.getElementById('invoice-overlay');
    if (overlay) overlay.classList.remove('open');
}

function renderInvoice() {
    var doc  = STATE.doctorSeleccionado;
    var esp = null;
    for (var n = 0; n < ESPECIALIDADES.length; n++) {
        if (ESPECIALIDADES[n].id === STATE.especialidadSeleccionada) { esp = ESPECIALIDADES[n]; break; }
    }
    var usuario = window.LUMED_USUARIO || {};

    var pacNombre, pacDNI, pacEmail, pacParentesco;
    if (STATE.tipoReserva === 'titular') {
        pacNombre = (usuario.nombre || '') + ' ' + (usuario.apellido || '');
        pacDNI    = usuario.dni || '\u2014';
        pacEmail  = usuario.correo || '\u2014';
        pacParentesco = 'Titular';
    } else {
        var p = STATE.pacienteSeleccionado || {};
        pacNombre = (p.nombre || '') + ' ' + (p.apellidoPat || '') + ' ' + (p.apellidoMat || '');
        pacDNI    = p.DNI || p.dni || '\u2014';
        pacEmail  = p.correo || '\u2014';
        pacParentesco = p.parentesco || 'Familiar';
    }

    var precio = STATE.subtotal != null ? Number(STATE.subtotal) : (doc ? Number(doc.precio) : 0);
    var igv = STATE.igv != null ? Number(STATE.igv) : Math.round(precio * 0.18 * 100) / 100;
    var total = STATE.total != null ? Number(STATE.total) : precio + igv;
    var now = new Date();
    var fechaEmision = now.toLocaleDateString('es-PE', { day:'2-digit', month:'2-digit', year:'numeric', timeZone: LIMA_TZ });
    var horaEmision  = now.toLocaleTimeString('es-PE', { hour:'2-digit', minute:'2-digit', timeZone: LIMA_TZ });

    setText('inv-numero', STATE.codigoReserva || '\u2014');
    setText('inv-fecha-emision', fechaEmision + ' ' + horaEmision);
    setText('inv-titular-nombre', ((usuario.nombre || '') + ' ' + (usuario.apellido || '')).trim() || '\u2014');
    setText('inv-titular-dni', 'DNI: ' + (usuario.dni || '\u2014'));
    setText('inv-titular-email', usuario.correo || '\u2014');
    setText('inv-paciente-nombre', pacNombre.trim() || '\u2014');
    setText('inv-paciente-dni', 'DNI: ' + pacDNI + ' - ' + pacParentesco);
    setText('inv-paciente-email', pacEmail);
    setText('inv-servicio', (esp ? esp.label : '') + ' \u2014 Consulta M\u00E9dica');
    setText('inv-medico', doc ? doc.nombre : '\u2014');
    setText('inv-fecha-cita', STATE.fechaSeleccionada ? formatDateShort(STATE.fechaSeleccionada) + ' a las ' + STATE.horaSeleccionada : '\u2014');
    setText('inv-duracion', (doc ? doc.duracion : '\u2014') + ' minutos');
    setText('inv-precio-base', 'S/. ' + precio.toFixed(2));
    setText('inv-igv', 'S/. ' + igv.toFixed(2));
    setText('inv-total', 'S/. ' + total.toFixed(2));
    setText('inv-codigo-footer', STATE.codigoReserva || '\u2014');
}

function printInvoice() {
    window.print();
}

function showWizardNotify(emoji, title, message, onClose) {
    var overlay = document.getElementById('wizard-notify-overlay');
    var emojiEl = document.getElementById('notify-emoji');
    var titleEl = document.getElementById('notify-title');
    var msgEl   = document.getElementById('notify-msg');

    if (emojiEl)  emojiEl.textContent = emoji;
    if (titleEl)  titleEl.textContent = title;
    if (msgEl)    msgEl.textContent = message;

    if (overlay) overlay.classList.add('open');
    overlay._onClose = onClose || null;
}

function closeWizardNotify() {
    var overlay = document.getElementById('wizard-notify-overlay');
    if (overlay) {
        overlay.classList.remove('open');
        if (typeof overlay._onClose === 'function') overlay._onClose();
    }
}

document.addEventListener('DOMContentLoaded', function() {
    cargarEspecialidades();
    cargarPacientesFamiliares();
    updateStepper();

    var btnPrev = document.getElementById('btn-prev');
    var btnNext = document.getElementById('btn-next');
    if (btnPrev) btnPrev.addEventListener('click', prevStep);
    if (btnNext) btnNext.addEventListener('click', function() {
        if (STATE.currentStep === 3 && validateStep(3)) {
            renderConfirmation();
        }
        nextStep();
    });

    var cardTitular  = document.getElementById('card-titular');
    var cardFamiliar = document.getElementById('card-familiar');
    if (cardTitular)  cardTitular.addEventListener('click',  function() { selectTipo('titular'); });
    if (cardFamiliar) cardFamiliar.addEventListener('click', function() { selectTipo('familiar'); });

    var btnPrevWeek = document.getElementById('btn-prev-week');
    var btnNextWeek = document.getElementById('btn-next-week');
    if (btnPrevWeek) btnPrevWeek.addEventListener('click', function() { changeWeek(-1); });
    if (btnNextWeek) btnNextWeek.addEventListener('click', function() { changeWeek(1); });

    var btnPayNow   = document.getElementById('btn-pay-now');
    var btnPayLater = document.getElementById('btn-pay-later');
    if (btnPayNow)   btnPayNow.addEventListener('click', pagarAhora);
    if (btnPayLater) btnPayLater.addEventListener('click', pagarDia);

    var btnVerFactura  = document.getElementById('btn-ver-factura');
    var btnCloseInv    = document.getElementById('btn-close-invoice');
    var btnPrintInv    = document.getElementById('btn-print-invoice');
    if (btnVerFactura) btnVerFactura.addEventListener('click', openInvoice);
    if (btnCloseInv)   btnCloseInv.addEventListener('click', closeInvoice);
    if (btnPrintInv)   btnPrintInv.addEventListener('click', printInvoice);

    var invoiceOverlay = document.getElementById('invoice-overlay');
    if (invoiceOverlay) {
        invoiceOverlay.addEventListener('click', function(e) { if (e.target === invoiceOverlay) closeInvoice(); });
    }

    var notifyClose  = document.getElementById('notify-close');
    var notifyOverlay = document.getElementById('wizard-notify-overlay');
    if (notifyClose)  notifyClose.addEventListener('click', closeWizardNotify);
    if (notifyOverlay) notifyOverlay.addEventListener('click', function(e) { if (e.target === notifyOverlay) closeWizardNotify(); });

    var btnLogout = document.getElementById('btn-cerrar-sesion');
    if (btnLogout) {
        btnLogout.addEventListener('click', function() {
            showWizardNotify('\uD83D\uDC4B', 'Cerrando sesi\u00F3n', '\u00BFEst\u00E1s seguro que deseas salir del sistema?');
            var overlay = document.getElementById('wizard-notify-overlay');
            if (overlay) overlay._onClose = function() { window.location.href = 'Login.jsp'; };
        });
    }

    var btnPrevEl = document.getElementById('btn-prev');
    if (btnPrevEl) btnPrevEl.style.display = 'none';

    var yearEl = document.getElementById('current-year');
    if (yearEl) yearEl.textContent = new Date().getFullYear();
});

window.STATE               = STATE;
window.nextStep            = nextStep;
window.prevStep            = prevStep;
window.goToStep            = goToStep;
window.selectTipo          = selectTipo;
window.changeWeek          = changeWeek;
window.openInvoice         = openInvoice;
window.closeInvoice        = closeInvoice;
window.printInvoice        = printInvoice;
window.closeWizardNotify   = closeWizardNotify;
window.showWizardNotify    = showWizardNotify;
window.renderConfirmation  = renderConfirmation;
window.cargarEspecialidades = cargarEspecialidades;
window.cargarDoctores       = cargarDoctores;
window.cargarHorarios       = cargarHorarios;
window.renderDoctors        = renderDoctors;
