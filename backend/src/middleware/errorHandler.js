'use strict';

function notFoundHandler(req, res) {
  res.status(404).json({ success: false, error: 'Ruta no encontrada' });
}

function errorHandler(err, req, res, next) {
  console.error('[Error]', err);
  const status = err.status || 500;
  res.status(status).json({
    success: false,
    error: status === 500 ? 'Error interno del servidor' : err.message,
  });
}

module.exports = {
  notFoundHandler,
  errorHandler,
};
