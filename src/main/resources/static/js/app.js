"use strict";
// Formulários destrutivos futuros devem declarar data-confirm com uma mensagem acessível.
document.addEventListener("submit", function (event) {
    const message = event.target.dataset.confirm;
    if (message && !window.confirm(message)) event.preventDefault();
});
