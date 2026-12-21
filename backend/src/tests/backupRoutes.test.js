'use strict';

const request = require('supertest');
const { createApp } = require('../app');
const backupRoutes = require('../routes/backupRoutes');

describe('Encrypted Backup Routes (/api/backup)', () => {
  let app;

  beforeEach(() => {
    backupRoutes.resetBackupStore();
    app = createApp();
  });

  test('PUT y GET /api/backup/:userId guardan y recuperan respaldo con checksum SHA-256', async () => {
    const putRes = await request(app)
      .put('/api/backup/pro-user-1')
      .send({ payload: '{"patients":2,"notes":5}' });

    expect(putRes.status).toBe(200);
    expect(putRes.body.status).toBe('OK');
    expect(putRes.body.checksum).toHaveLength(64);

    const getRes = await request(app).get('/api/backup/pro-user-1');
    expect(getRes.status).toBe(200);
    expect(getRes.body.payload).toBe('{"patients":2,"notes":5}');
    expect(getRes.body.checksum).toBe(putRes.body.checksum);
  });

  test('GET /api/backup/:userId devuelve 404 si no hay respaldo', async () => {
    const res = await request(app).get('/api/backup/inexistente');
    expect(res.status).toBe(404);
  });
});
