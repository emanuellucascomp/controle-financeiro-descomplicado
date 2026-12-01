"use strict";
// Conversão numérica exclusivamente para desenho. Cálculos financeiros são feitos no servidor com BigDecimal.
const comparison = document.getElementById("income-expense-chart");
const currency = new Intl.NumberFormat("pt-BR", { style: "currency", currency: "BRL" });
if (comparison && typeof Chart !== "undefined") {
    new Chart(comparison, {
        type: "bar",
        data: { labels: ["Receitas", "Despesas"], datasets: [
            { label: "Previsto", data: [Number(comparison.dataset.incomeExpected), Number(comparison.dataset.expenseExpected)], backgroundColor: "#c6d8c9", borderRadius: 5 },
            { label: "Recebido / consumo", data: [Number(comparison.dataset.incomeActual), Number(comparison.dataset.expenseActual)], backgroundColor: ["#176b50", "#b45345"], borderRadius: 5 }
        ] },
        options: { responsive: true, maintainAspectRatio: false, plugins: { tooltip: { callbacks: { label: c => c.dataset.label + ": " + currency.format(c.parsed.y) } } }, scales: { y: { beginAtZero: true, ticks: { callback: value => currency.format(value) } } } }
    });
}
const category = document.getElementById("category-chart");
if (category && typeof Chart !== "undefined") {
    const rows = [...document.querySelectorAll("#category-chart-data tr")];
    new Chart(category, { type: "doughnut", data: { labels: rows.map(r => r.dataset.label), datasets: [{ data: rows.map(r => Number(r.dataset.value)), backgroundColor: ["#176b50", "#6c9779", "#b7c9a5", "#d8be82", "#bd8065", "#668b98", "#a69cbd", "#9cab77"], borderWidth: 2 }] }, options: { responsive: true, maintainAspectRatio: false, plugins: { legend: { position: "bottom" }, tooltip: { callbacks: { label: c => c.label + ": " + currency.format(c.parsed) } } } } });
}
