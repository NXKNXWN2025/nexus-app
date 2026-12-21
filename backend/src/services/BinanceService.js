const crypto = require('crypto');
const axios = require('axios');

class BinanceService {
  constructor() {
    this.apiKey = process.env.BINANCE_API_KEY;
    this.secretKey = process.env.BINANCE_SECRET_KEY;
    this.baseUrl = 'https://bpay.binanceapi.com';
  }

  generateSignature(payload, timestamp, nonce) {
    const payloadString = payload ? JSON.stringify(payload) : '';
    const message = `${timestamp}\n${nonce}\n${payloadString}\n`;
    return crypto
      .createHmac('sha512', this.secretKey)
      .update(message)
      .digest('hex')
      .toUpperCase();
  }

  generateNonce(length = 32) {
    const chars = 'abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789';
    let result = '';
    for (let i = 0; i < length; i++) {
        result += chars.charAt(Math.floor(Math.random() * chars.length));
    }
    return result;
  }

  async createOrder(merchantTradeNo, amount, description) {
    const endpoint = '/binancepay/openapi/v2/order';
    const body = {
      env: {
        terminalType: 'APP'
      },
      merchantTradeNo: merchantTradeNo,
      orderAmount: amount,
      currency: 'USDT',
      goods: {
        goodsType: '01',
        goodsCategory: 'Z000',
        referenceGoodsId: merchantTradeNo,
        goodsName: description,
        goodsDetail: description
      }
    };

    const timestamp = Date.now().toString();
    const nonce = this.generateNonce();
    const signature = this.generateSignature(body, timestamp, nonce);

    try {
      const response = await axios.post(`${this.baseUrl}${endpoint}`, body, {
        headers: {
          'Content-Type': 'application/json',
          'BinancePay-Timestamp': timestamp,
          'BinancePay-Nonce': nonce,
          'BinancePay-Certificate-SN': this.apiKey, // Note: In real life, use API Key here to identify request if required, or Certificate SN mapping
          'BinancePay-Signature': signature
        }
      });
      
      if (response.data.status === 'SUCCESS') {
        return response.data.data; // { checkoutUrl, qrcodeLink, ... }
      }
      throw new Error(`Binance API Error: ${response.data.errorMessage}`);
    } catch (error) {
      console.error('Binance createOrder Error:', error?.response?.data || error.message);
      throw error;
    }
  }

  verifyWebhookSignature(headers, payloadRaw) {
    // La seguridad obligatoria para validar el payload de Binance
    // Se extraen los headers necesarios y se verifica vs. PublicKey (Certificate-SN)
    const signature = headers['binancepay-signature'];
    const timestamp = headers['binancepay-timestamp'];
    const nonce = headers['binancepay-nonce'];
    
    // Obtener la clave pública de Binance Pay que corresponda a BinancePay-Certificate-SN.
    // Debería estar cacheada u obtenerse dinámicamente de Binance.
    const merchantPublicKey = process.env.BINANCE_PUBLIC_KEY; 

    // Simplificación de validación RSA. En producción se usa `crypto.createVerify('RSA-SHA256')`
    const message = `${timestamp}\n${nonce}\n${payloadRaw}\n`;
    
    const verifier = crypto.createVerify('RSA-SHA256');
    verifier.update(message);
    const isValid = verifier.verify(merchantPublicKey, signature, 'base64');
    
    return isValid;
  }
}

module.exports = new BinanceService();
