"use strict";
// Apenas desenho: totais e diferenças monetárias são calculados no servidor com BigDecimal.
(() => {
    const rows = [...document.querySelectorAll("#report-month-data tr")];
    if (!rows.length || typeof Chart === "undefined") return;
    const money = new Intl.NumberFormat("pt-BR", { style: "currency", currency: "BRL" });
    const draw = (id, series) => {
        const canvas = document.getElementById(id);
        if (!canvas) return;
        new Chart(canvas, {
            type: "line",
            data: { labels: rows.map(r => r.dataset.month), datasets: series.map(([label, field, color]) => ({ label, data: rows.map(r => Number(r.dataset[field])), borderColor: color, backgroundColor: color, tension: 0.15 })) },
            options: { responsive: true, maintainAspectRatio: false, plugins: { tooltip: { callbacks: { label: c => c.dataset.label + ": " + money.format(c.parsed.y) } } }, scales: { y: { ticks: { callback: value => money.format(value) } } } }
        });
    };
    draw("report-consumption-chart", [["Receitas recebidas", "income", "#176b50"], ["Consumo total", "consumption", "#b45345"], ["Resultado", "result", "#315e83"]]);
    draw("report-bank-chart", [["Saldo bancário", "bank", "#315e83"], ["Reservado", "reserved", "#9a6700"], ["Livre", "free", "#176b50"]]);
})();
