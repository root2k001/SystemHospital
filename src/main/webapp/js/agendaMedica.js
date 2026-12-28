'use strict';

document.addEventListener('DOMContentLoaded', function () {
    cargarAgenda();

    var logout = document.getElementById('btn-cerrar-sesion');
    if (logout) {
        logout.addEventListener('click', function () {
            fetch('GestionUsuarioServlet', {
                method: 'POST',
                headers: { 'Content-Type': 'application/json' },
                body: JSON.stringify({ accion: 'cerrarSesion' })
            }).finally(function () {
                window.location.href = 'Login.jsp';
            });
        });
    }

    var cancel = document.getElementById('clinical-cancel');
    if (cancel) cancel.addEventListener('click', cerrarModalClinico);

    var overlay = document.getElementById('clinical-modal-overlay');
    if (overlay) {
        overlay.addEventListener('click', function (event) {
            if (event.target === overlay) cerrarModalClinico();
        });
    }

    var form = document.getElementById('clinical-form');
    if (form) {
        form.addEventListener('submit', function (event) {
            event.preventDefault();
            guardarDatosClinicos();
        });
    }
});

function cargarAgenda() {
    fetch('AgendaMedicaServlet')
        .then(function (res) {
            if (!res.ok) throw new Error('HTTP ' + res.status);
            return res.json();
        })
        .then(function (data) {
            renderAgenda(Array.isArray(data) ? data : []);
        })
        .catch(function () {
            document.getElementById('agenda-loading').textContent = 'No se pudo cargar la agenda.';
        });
}

function renderAgenda(citas) {
    var loading = document.getElementById('agenda-loading');
    var table = document.getElementById('agenda-table');
    var empty = document.getElementById('agenda-empty');
    var tbody = document.getElementById('agenda-tbody');

    loading.style.display = 'none';
    tbody.replaceChildren();

    if (!citas.length) {
        table.style.display = 'none';
        empty.style.display = 'block';
        return;
    }

    table.style.display = 'table';
    empty.style.display = 'none';

    citas.forEach(function (cita) {
        var estado = (cita.estado || '').toLowerCase();
        var tr = document.createElement('tr');
        tr.appendChild(celda(cita.fecha || '—'));
        tr.appendChild(celda(cita.hora || '—'));
        tr.appendChild(celda(((cita.pacNombre || '') + ' ' + (cita.pacApellido || '')).trim() || '—'));
        tr.appendChild(celda(cita.motivo || '—'));
        tr.appendChild(celdaBadge(cita.estado || '—', estado));
        tr.appendChild(celdaAccion(cita, estado));
        tbody.appendChild(tr);
    });
}

function celda(text) {
    var td = document.createElement('td');
    td.textContent = text;
    return td;
}

function celdaBadge(text, estado) {
    var td = document.createElement('td');
    var span = document.createElement('span');
    var badge = estado === 'completada' ? 'badge-completada'
        : estado === 'cancelada' ? 'badge-cancelada'
        : 'badge-reservada';
    span.className = 'badge ' + badge;
    span.textContent = text;
    td.appendChild(span);
    return td;
}

function celdaAccion(cita, estado) {
    var td = document.createElement('td');
    var datosBtn = document.createElement('button');
    datosBtn.type = 'button';
    datosBtn.className = 'btn-datos-clinicos';
    datosBtn.textContent = 'Datos clínicos';
    datosBtn.addEventListener('click', function () { abrirModalClinico(cita); });
    td.appendChild(datosBtn);

    if (estado === 'reservada') {
        var btn = document.createElement('button');
        btn.type = 'button';
        btn.className = 'btn-completar';
        btn.textContent = 'Marcar completada';
        btn.addEventListener('click', function () { completarCita(cita.id); });
        td.appendChild(btn);
    }
    return td;
}

function abrirModalClinico(cita) {
    fetch('AgendaMedicaServlet?accion=datosClinicos&consultaId=' + encodeURIComponent(cita.id))
        .then(function (res) { return res.json().then(function (data) { return { ok: res.ok, data: data }; }); })
        .then(function (result) {
            if (!result.ok) {
                mostrarFeedback(result.data.error || result.data.mensaje || 'No se pudieron cargar los datos clínicos.', false);
                return;
            }
            var data = result.data || {};
            document.getElementById('clinical-consulta-id').value = String(cita.id);
            document.getElementById('clinical-modal-patient').textContent =
                ((cita.pacNombre || '') + ' ' + (cita.pacApellido || '')).trim() || 'Paciente';
            document.getElementById('clinical-peso').value = data.peso || '';
            document.getElementById('clinical-altura').value = data.altura || '';
            document.getElementById('clinical-sangre').value = data.tipoDeSangre || '';
            document.getElementById('clinical-modal-overlay').hidden = false;
        })
        .catch(function () {
            mostrarFeedback('Error de red al cargar los datos clínicos.', false);
        });
}

function cerrarModalClinico() {
    var overlay = document.getElementById('clinical-modal-overlay');
    if (overlay) overlay.hidden = true;
}

function guardarDatosClinicos() {
    var consultaId = Number(document.getElementById('clinical-consulta-id').value || 0);
    fetch('AgendaMedicaServlet', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({
            accion: 'actualizarDatosClinicos',
            consultaId: consultaId,
            peso: document.getElementById('clinical-peso').value.trim(),
            altura: document.getElementById('clinical-altura').value.trim(),
            tipoSangre: document.getElementById('clinical-sangre').value.trim()
        })
    })
        .then(function (res) { return res.json().then(function (data) { return { ok: res.ok, data: data }; }); })
        .then(function (result) {
            mostrarFeedback(result.data.mensaje || (result.ok ? 'Datos clínicos actualizados.' : 'No se pudieron guardar los datos clínicos.'), result.ok);
            if (result.ok) {
                cerrarModalClinico();
                cargarAgenda();
            }
        })
        .catch(function () {
            mostrarFeedback('Error de red al guardar los datos clínicos.', false);
        });
}

function completarCita(consultaId) {
    fetch('AgendaMedicaServlet', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ accion: 'completar', consultaId: consultaId })
    })
        .then(function (res) { return res.json().then(function (data) { return { ok: res.ok, data: data }; }); })
        .then(function (result) {
            mostrarFeedback(result.data.mensaje || (result.ok ? 'Cita actualizada.' : 'No se pudo completar la cita.'), result.ok);
            if (result.ok) cargarAgenda();
        })
        .catch(function () {
            mostrarFeedback('Error de red al completar la cita.', false);
        });
}

function mostrarFeedback(mensaje, ok) {
    var el = document.getElementById('agenda-feedback');
    if (!el) return;
    el.hidden = false;
    el.textContent = mensaje;
    el.className = 'agenda-feedback ' + (ok ? 'ok' : 'error');
}
