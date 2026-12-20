/* Shared DOM helpers: escape text and avoid HTML injection. */
'use strict';

function escapeHtml(value) {
    return String(value == null ? '' : value)
        .replace(/&/g, '&amp;')
        .replace(/</g, '&lt;')
        .replace(/>/g, '&gt;')
        .replace(/"/g, '&quot;')
        .replace(/'/g, '&#39;');
}

function setText(id, value) {
    var el = document.getElementById(id);
    if (el) {
        el.textContent = value == null ? '' : String(value);
    }
}

function isSafeImageDataUrl(value) {
    return typeof value === 'string'
        && /^data:image\/(jpeg|jpg|png|webp|gif);base64,[A-Za-z0-9+/=\s]+$/i.test(value);
}

function replaceWithImage(container, src, className, alt) {
    if (!container) return;
    container.replaceChildren();
    if (!isSafeImageDataUrl(src)) {
        return;
    }
    var img = document.createElement('img');
    img.src = src;
    img.alt = alt || 'foto';
    if (className) {
        img.className = className;
    }
    container.appendChild(img);
}

window.escapeHtml = escapeHtml;
window.setText = setText;
window.isSafeImageDataUrl = isSafeImageDataUrl;
window.replaceWithImage = replaceWithImage;
