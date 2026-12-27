import 'dart:convert';

import 'package:http/http.dart' as http;

import '../models/catalog_models.dart';

const apiBaseUrl = String.fromEnvironment(
  'API_BASE_URL',
  defaultValue: 'http://10.0.2.2:8000/api/v1',
);

class ApiException implements Exception {
  const ApiException(this.message, {this.statusCode});

  final String message;
  final int? statusCode;

  @override
  String toString() => message;
}

class AyurbotApi {
  AyurbotApi({http.Client? client, String? baseUrl})
    : _client = client ?? http.Client(),
      _baseUrl = (baseUrl ?? apiBaseUrl).replaceFirst(RegExp(r'/+$'), '');

  final http.Client _client;
  final String _baseUrl;

  Future<List<Medicine>> getMedicines({
    String query = '',
    String region = '',
  }) async {
    final payload = await _get('/catalog/medicines', {
      'query': query,
      'region': region,
    });
    return _listFromPayload(
      payload,
      'medicines',
    ).map(Medicine.fromJson).toList(growable: false);
  }

  Future<List<Vaidya>> getVaidhyas({
    String region = '',
    String language = '',
  }) async {
    final payload = await _get('/catalog/vaidhyas', {
      'region': region,
      'language': language,
    });
    return _listFromPayload(payload, 'vaidhyas')
        .map(Vaidya.fromJson)
        .where((vaidya) => vaidya.credentialVerified || vaidya.isDemo)
        .toList(growable: false);
  }

  Future<void> createConsultationRequest({
    required String vaidhyaId,
    required String fullName,
    required String phone,
    required String preferredLanguage,
    required DateTime preferredTime,
  }) async {
    final uri = Uri.parse('$_baseUrl/consultation-requests');
    late http.Response response;
    try {
      response = await _client.post(
        uri,
        headers: const {
          'Content-Type': 'application/json',
          'Accept': 'application/json',
        },
        body: jsonEncode({
          'vaidhya_id': vaidhyaId,
          'full_name': fullName.trim(),
          'phone': phone.trim(),
          'preferred_language': preferredLanguage.trim(),
          'preferred_time': preferredTime.toUtc().toIso8601String(),
          'consent': true,
        }),
      );
    } on Exception {
      throw const ApiException(
        'Could not reach Ayurbot. Check your connection and try again.',
      );
    }
    _ensureSuccess(response);
  }

  Future<Object?> _get(String path, Map<String, String> queryParameters) async {
    final uri = Uri.parse('$_baseUrl$path')
        .replace(queryParameters: queryParameters);
    late http.Response response;
    try {
      response = await _client.get(
        uri,
        headers: const {'Accept': 'application/json'},
      );
    } on Exception {
      throw const ApiException(
        'Could not reach Ayurbot. Check your connection and try again.',
      );
    }
    _ensureSuccess(response);
    try {
      return jsonDecode(response.body);
    } on FormatException {
      throw const ApiException('Ayurbot returned an unreadable response.');
    }
  }

  void _ensureSuccess(http.Response response) {
    if (response.statusCode >= 200 && response.statusCode < 300) return;
    throw ApiException(
      'Request failed (${response.statusCode}). Please try again.',
      statusCode: response.statusCode,
    );
  }

  List<Map<String, dynamic>> _listFromPayload(Object? payload, String key) {
    Object? items = payload;
    if (payload is Map<String, dynamic>) {
      items = payload[key];
      if (items == null && payload['data'] is List) items = payload['data'];
      if (items == null && payload['data'] is Map<String, dynamic>) {
        items = (payload['data'] as Map<String, dynamic>)[key];
      }
    }
    if (items is! List) {
      throw const ApiException(
        'Ayurbot returned an unexpected catalog response.',
      );
    }
    return items
        .whereType<Map>()
        .map((item) => Map<String, dynamic>.from(item))
        .toList(growable: false);
  }
}
