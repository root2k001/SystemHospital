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
    if (estado === 'reservada') {
        var btn = document.createElement('button');
        btn.type = 'button';
        btn.className = 'btn-completar';
        btn.textContent = 'Marcar completada';
        btn.addEventListener('click', function () { completarCita(cita.id); });
        td.appendChild(btn);
    } else {
        td.textContent = '—';
    }
    return td;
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
