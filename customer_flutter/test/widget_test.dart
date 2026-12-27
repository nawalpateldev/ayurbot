import 'dart:convert';

import 'package:customer_flutter/api/ayurbot_api.dart';
import 'package:customer_flutter/main.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:http/http.dart' as http;
import 'package:http/testing.dart';

void main() {
  testWidgets('shows live catalog response and opens medicine details', (
    tester,
  ) async {
    final client = MockClient((request) async {
      if (request.url.path.endsWith('/catalog/medicines')) {
        return http.Response(
          jsonEncode({
            'data': {
              'medicines': [
                {
                  'id': 'm-1',
                  'name': 'Ashwagandha tablets',
                  'brand_name': 'Ayur Herb',
                  'region': 'Kerala',
                },
              ],
            },
          }),
          200,
        );
      }
      return http.Response(jsonEncode({'vaidhyas': []}), 200);
    });

    await tester.pumpWidget(
      AyurbotApp(
        api: AyurbotApi(client: client, baseUrl: 'https://api.test/api/v1'),
      ),
    );
    await tester.pumpAndSettle();

    expect(find.text('Ashwagandha tablets'), findsOneWidget);
    await tester.tap(find.text('Ashwagandha tablets'));
    await tester.pumpAndSettle();
    expect(find.text('Medicine details'), findsOneWidget);
    expect(find.text('Ayur Herb'), findsOneWidget);
  });

  testWidgets('shows request errors and retry instead of fallback catalog', (
    tester,
  ) async {
    final client = MockClient((_) async => http.Response('unavailable', 503));

    await tester.pumpWidget(
      AyurbotApp(
        api: AyurbotApi(client: client, baseUrl: 'https://api.test/api/v1'),
      ),
    );
    await tester.pumpAndSettle();

    expect(
      find.text('Request failed (503). Please try again.'),
      findsOneWidget,
    );
    expect(find.text('Retry'), findsOneWidget);
    expect(find.text('Ashwagandha tablets'), findsNothing);
  });

  testWidgets('labels demo Vaidyas unverified and disables appointments', (
    tester,
  ) async {
    final client = MockClient((request) async {
      if (request.url.path.endsWith('/catalog/medicines')) {
        return http.Response(
          jsonEncode({
            'data': [
              {'id': 1, 'name': 'DEMO - Sample medicine'},
            ],
          }),
          200,
        );
      }
      return http.Response(
        jsonEncode({
          'data': [
            {
              'id': 21,
              'name': 'DEMO - Sample Vaidya (NOT VERIFIED)',
              'specialty': 'Demo profile only',
              'region': 'Kerala',
              'consultation_languages': ['Malayalam'],
              'credential_status': 'pending',
              'credential_verified': false,
              'is_demo': true,
            },
          ],
        }),
        200,
      );
    });

    await tester.pumpWidget(
      AyurbotApp(
        api: AyurbotApi(client: client, baseUrl: 'https://api.test/api/v1'),
      ),
    );
    await tester.pumpAndSettle();
    await tester.tap(find.text('Vaidhyas'));
    await tester.pumpAndSettle();

    expect(find.text('DEMO - Sample Vaidya (NOT VERIFIED)'), findsOneWidget);
    expect(find.text('DEMO - NOT VERIFIED'), findsOneWidget);
    expect(find.text('Credentials verified'), findsNothing);
    expect(find.text('Request an appointment'), findsNothing);
    expect(
      find.text('Demo profile only. Appointment requests are disabled.'),
      findsOneWidget,
    );
  });
}
