'use strict';

function optional(name, fallback = undefined) {
  return process.env[name] ?? fallback;
}

function requireInProduction(name) {
  const value = process.env[name];
  if (!value && process.env.NODE_ENV === 'production') {
    throw new Error(`Variable de entorno requerida en producción: ${name}`);
  }
  return value;
}

module.exports = {
  port: parseInt(optional('PORT', '3000'), 10),
  nodeEnv: optional('NODE_ENV', 'development'),
  isProduction: optional('NODE_ENV', 'development') === 'production',

  clientApiKey: optional('NEXUS_CLIENT_API_KEY'),
  adminApiKey: optional('NEXUS_ADMIN_API_KEY'),

  databaseUrl: optional('DATABASE_URL'),

  binanceApiKey: optional('BINANCE_API_KEY'),
  binanceSecretKey: optional('BINANCE_SECRET_KEY'),
  binancePublicKey: optional('BINANCE_PUBLIC_KEY'),

  fintechC2pUrl: optional('FINTECH_C2P_URL'),
  fintechApiKey: optional('FINTECH_API_KEY'),
  fintechMerchantId: optional('FINTECH_MERCHANT_ID'),

  supabaseUrl: optional('SUPABASE_URL'),
  supabaseServiceKey: optional('SUPABASE_SERVICE_KEY'),

  imapUser: optional('IMAP_USER'),
  imapPassword: optional('IMAP_PASSWORD'),
  imapHost: optional('IMAP_HOST', 'imap.gmail.com'),
  imapPort: parseInt(optional('IMAP_PORT', '993'), 10),
  imapTlsRejectUnauthorized: optional('IMAP_TLS_REJECT_UNAUTHORIZED', 'true') !== 'false',

  premiumDurationDays: parseInt(optional('PREMIUM_DURATION_DAYS', '30'), 10),
  minManualPaymentAmount: parseFloat(optional('MIN_MANUAL_PAYMENT_AMOUNT', '1')),
  binancePlanAmountUsdt: parseFloat(optional('BINANCE_PLAN_AMOUNT_USDT', '20')),
  minPagoMovilBsAmount: parseFloat(optional('MIN_PAGOMOVIL_BS_AMOUNT', '100')),

  ownerNotifyEmail: optional('OWNER_NOTIFY_EMAIL'),
  resendApiKey: optional('RESEND_API_KEY'),
  resendFromEmail: optional('RESEND_FROM_EMAIL', 'Nexus Studios <no-reply@nexus-app.local>'),
  smtpHost: optional('SMTP_HOST', 'smtp.gmail.com'),
  smtpPort: parseInt(optional('SMTP_PORT', '465'), 10),
  smtpUser: optional('SMTP_USER'),
  smtpPassword: optional('SMTP_PASSWORD'),

  promoNexus2042Enabled: optional('PROMO_NEXUS2042_ENABLED', 'true') !== 'false',

  geminiApiKey: optional('GEMINI_API_KEY'),
  geminiModel: optional('GEMINI_MODEL', 'gemini-3-flash-preview'),
  geminiTtsModel: optional('GEMINI_TTS_MODEL', 'gemini-2.5-flash-preview-tts'),
  openAiApiKey: optional('OPENAI_API_KEY'),
  openAiModel: optional('OPENAI_MODEL', 'gpt-4o-mini'),
  openRouterApiKey: optional('OPENROUTER_API_KEY'),
  openRouterModels: optional(
    'OPENROUTER_MODELS',
    'nvidia/nemotron-3.5-lightning:free,google/gemma-4-26b-a4b-it:free,google/gemma-4-31b-it:free,z-ai/glm-5.3:free,openrouter/free'
  ),
  groqApiKey: optional('GROQ_API_KEY'),
  groqModel: optional('GROQ_MODEL', 'llama-3.3-70b-versatile'),
  freePlanDailyLimit: parseInt(optional('FREE_PLAN_DAILY_LIMIT', '25'), 10),
  deluxePlanDailyLimit: parseInt(optional('DELUXE_PLAN_DAILY_LIMIT', '100'), 10),

  requireInProduction,
};
