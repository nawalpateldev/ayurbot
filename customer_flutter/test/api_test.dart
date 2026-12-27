import 'dart:convert';

import 'package:customer_flutter/api/ayurbot_api.dart';
import 'package:customer_flutter/screens/appointment_screen.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:http/http.dart' as http;
import 'package:http/testing.dart';

void main() {
  group('AyurbotApi', () {
    test('requests catalog with the documented path and filters', () async {
      late Uri requestedUri;
      final api = AyurbotApi(
        baseUrl: 'https://example.test/api/v1/',
        client: MockClient((request) async {
          requestedUri = request.url;
          return http.Response(
            jsonEncode({
              'data': [
                {
                  'id': 9,
                  'name': 'Triphala',
                  'brand': 'Ayur Brand',
                  'price_paise': 12500,
                  'seller': {
                    'id': 4,
                    'name': 'Regional Vaidya Store',
                    'region': 'Kerala',
                  },
                },
              ],
              'meta': {'current_page': 1},
            }),
            200,
          );
        }),
      );

      final medicines = await api.getMedicines(
        query: 'triphala',
        region: 'Kerala',
      );

      expect(requestedUri.path, '/api/v1/catalog/medicines');
      expect(requestedUri.queryParameters, {
        'query': 'triphala',
        'region': 'Kerala',
      });
      expect(medicines.single.name, 'Triphala');
      expect(medicines.single.brandName, 'Ayur Brand');
      expect(medicines.single.priceInr, 125);
      expect(medicines.single.region, 'Kerala');
      expect(medicines.single.sellerName, 'Regional Vaidya Store');
    });

    test('uses backend credential review status, not seller approval', () async {
      final api = AyurbotApi(
        baseUrl: 'https://example.test/api/v1',
        client: MockClient((_) async {
          return http.Response(
            jsonEncode({
              'data': [
                {
                  'id': 1,
                  'name': 'Verified',
                  'specialty': 'Ayurveda',
                  'consultation_languages': ['Hindi'],
                  'credential_status': 'approved',
                },
                {
                  'id': 2,
                  'name': 'Seller-approved only',
                  'approval_status': 'approved',
                },
                {
                  'id': 3,
                  'name': 'DEMO - Sample Vaidya',
                  'credential_status': 'pending',
                  'credential_verified': false,
                  'is_demo': true,
                },
              ],
            }),
            200,
          );
        }),
      );

      final vaidhyas = await api.getVaidhyas(region: 'Kerala', language: 'en');

      expect(vaidhyas.map((person) => person.id), ['1', '3']);
      expect(vaidhyas.first.credentialVerified, isTrue);
      expect(vaidhyas.first.title, 'Ayurveda');
      expect(vaidhyas.first.languages, ['Hindi']);
      expect(vaidhyas.last.isDemo, isTrue);
      expect(vaidhyas.last.credentialVerified, isFalse);
    });

    test('posts appointment consent and contact fields to the API', () async {
      late http.Request captured;
      final api = AyurbotApi(
        baseUrl: 'https://example.test/api/v1',
        client: MockClient((request) async {
          captured = request;
          return http.Response('', 201);
        }),
      );
      final preferredTime = DateTime.utc(2027, 1, 4, 10);

      await api.createConsultationRequest(
        vaidhyaId: 'v-21',
        fullName: '  Anu Rao ',
        phone: '+91 98765 43210',
        preferredLanguage: 'English',
        preferredTime: preferredTime,
      );

      expect(captured.method, 'POST');
      expect(captured.url.path, '/api/v1/consultation-requests');
      expect(jsonDecode(captured.body), {
        'vaidhya_id': 'v-21',
        'full_name': 'Anu Rao',
        'phone': '+91 98765 43210',
        'preferred_language': 'English',
        'preferred_time': '2027-01-04T10:00:00.000Z',
        'consent': true,
      });
    });

    test('does not treat a non-success response as a sent request', () async {
      final api = AyurbotApi(
        baseUrl: 'https://example.test/api/v1',
        client: MockClient((_) async => http.Response('failure', 422)),
      );

      expect(
        () => api.createConsultationRequest(
          vaidhyaId: 'v-1',
          fullName: 'Anu Rao',
          phone: '9876543210',
          preferredLanguage: 'English',
          preferredTime: DateTime(2027, 1, 4, 10),
        ),
        throwsA(
          isA<ApiException>().having(
            (error) => error.statusCode,
            'statusCode',
            422,
          ),
        ),
      );
    });
  });

  group('Appointment validation', () {
    test('requires a full name and 10–15 phone digits', () {
      expect(validateFullName(' '), isNotNull);
      expect(validateFullName('Anu Rao'), isNull);
      expect(validatePhone('123456789'), isNotNull);
      expect(validatePhone('+91 98765 43210'), isNull);
      expect(validatePhone('1234567890123456'), isNotNull);
    });
  });
}
