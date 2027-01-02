'use strict';

const request = require('supertest');
const { createApp } = require('../app');
const liveTrainingEngine = require('../services/nexusLiveTrainingEngine');
const aiProxyService = require('../services/aiProxyService');

describe('Nexus Live Human Conversational Training Engine & Smart Reminders', () => {
  test('genera el entrenamiento amplio en español con autoría Jhon Arias, lista negra, 3 tiempos, maestría psicológica y 12 diálogos de oro', () => {
    const prompt = liveTrainingEngine.buildLiveHumanTrainingPrompt({
      language: 'es',
      assistantStyle: 'empathetic',
      socraticMirror: true,
    });

    expect(prompt).toContain('Jhon Arias');
    expect(prompt).toContain('Asistencia psicológica inteligente');
    expect(prompt).toContain('LISTA NEGRA ABSOLUTA');
    expect(prompt).toContain('Entiendo');
    expect(prompt).toContain('ARQUITECTURA HABLADA EN 3 TIEMPOS');
    expect(prompt).toContain('OÍDO REAL');
    expect(prompt).toContain('MAESTRÍA PSICOLÓGICA APLICADA');
    expect(prompt).toContain('OCHO MANIOBRAS PARA ROMPER EL MOLDE');
    expect(prompt).toContain('PLAYBOOK DE 12 DIÁLOGOS DE ORO');
    expect(prompt).toContain('[Escenario 1 — Procrastinación / Autoengaño]');
    expect(prompt).toContain('[Escenario 12 — Crisis de identidad y propósito]');
    expect(prompt).toContain('MODO ESPEJO SOCRÁTICO REFORZADO');
  });

  test('soporta los 6 estilos calibrados incluyendo direct y mentor', () => {
    const styles = ['empathetic', 'practical', 'analytical', 'clinical', 'direct', 'mentor'];
    for (const style of styles) {
      expect(liveTrainingEngine.ENHANCED_STYLE_PROMPTS[style]).toBeTruthy();
      const prompt = liveTrainingEngine.buildLiveHumanTrainingPrompt({
        language: 'es',
        assistantStyle: style,
      });
      expect(prompt).toContain(liveTrainingEngine.ENHANCED_STYLE_PROMPTS[style]);
    }
  });

  test('genera versión en inglés con Jhon Arias cuando language=en', () => {
    const prompt = liveTrainingEngine.buildLiveHumanTrainingPrompt({
      language: 'en',
      assistantStyle: 'direct',
    });
    expect(prompt).toContain('Jhon Arias');
    expect(prompt).toContain('ZERO ROBOTIC FILLERS');
    expect(prompt).toContain('GOLDEN VOICE EXAMPLES');
  });

  test('buildLiveSystemPrompt integra entrenamiento humano, Jhon Arias y conserva Comprensión Activa', () => {
    const fullPrompt = aiProxyService.buildLiveSystemPrompt({
      assistantName: 'Áurea',
      language: 'es',
      assistantStyle: 'direct',
      socraticMirror: true,
    });
    expect(fullPrompt).toContain('Jhon Arias');
    expect(fullPrompt).toContain('Comprensión Activa');
    expect(fullPrompt).toContain('ENTRENAMIENTO PROFUNDO DE VOZ HUMANA');
    expect(fullPrompt).toContain('Directo sin filtro');
  });

  test('GET /api/ai/smart-reminder devuelve recordatorio cada 4 horas y prioriza sesiones pendientes', async () => {
    const app = createApp();
    const resPending = await request(app).get('/api/ai/smart-reminder?pendingSessions=2&language=es');
    expect(resPending.status).toBe(200);
    expect(resPending.body.success).toBe(true);
    expect(resPending.body.intervalHours).toBe(4);
    expect(resPending.body.creator).toBe('Jhon Arias');
    expect(resPending.body.reminder.body).toContain('2 sesiones');

    const resNormal = await request(app).get('/api/ai/smart-reminder?hour=12&language=es');
    expect(resNormal.status).toBe(200);
    expect(resNormal.body.reminder.title).toBeTruthy();
    expect(resNormal.body.reminder.body).toBeTruthy();
  });
});
