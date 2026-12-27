class Medicine {
  const Medicine({
    required this.id,
    required this.name,
    this.brandName,
    this.description,
    this.ingredients,
    this.usageInstructions,
    this.dosage,
    this.category,
    this.region,
    this.sellerName,
    this.priceInr,
  });

  final String id;
  final String name;
  final String? brandName;
  final String? description;
  final String? ingredients;
  final String? usageInstructions;
  final String? dosage;
  final String? category;
  final String? region;
  final String? sellerName;
  final num? priceInr;

  factory Medicine.fromJson(Map<String, dynamic> json) {
    final seller = json['seller'];
    final sellerData = seller is Map
        ? Map<String, dynamic>.from(seller)
        : const <String, dynamic>{};
    final pricePaise = _number(json['price_paise']);
    final priceInr =
        _number(json['price_inr'] ?? json['priceInr']) ??
        (pricePaise == null ? null : pricePaise / 100);

    return Medicine(
      id: _stringValue(json['id']),
      name: _stringValue(json['name'], fallback: 'Unnamed medicine'),
      brandName: _optionalString(
        json['brand_name'] ?? json['brandName'] ?? json['brand'],
      ),
      description: _optionalString(json['description']),
      ingredients: _optionalString(json['ingredients']),
      usageInstructions: _optionalString(
        json['usage_instructions'] ?? json['usageInstructions'],
      ),
      dosage: _optionalString(json['dosage']),
      category: _optionalString(json['category']),
      region: _optionalString(json['region'] ?? sellerData['region']),
      sellerName: _optionalString(sellerData['name']),
      priceInr: priceInr,
    );
  }
}

class Vaidya {
  const Vaidya({
    required this.id,
    required this.name,
    required this.credentialVerified,
    this.isDemo = false,
    this.title,
    this.clinicName,
    this.region,
    this.languages = const [],
    this.experienceYears,
    this.bio,
  });

  final String id;
  final String name;
  final bool credentialVerified;
  final bool isDemo;
  final String? title;
  final String? clinicName;
  final String? region;
  final List<String> languages;
  final int? experienceYears;
  final String? bio;

  factory Vaidya.fromJson(Map<String, dynamic> json) {
    final isDemo = json['is_demo'] == true;
    final credentialStatus = _stringValue(
      json['credential_status'] ?? json['credentialStatus'],
    ).toLowerCase();
    return Vaidya(
      id: _stringValue(json['id']),
      name: _stringValue(json['name'], fallback: 'Vaidya'),
      credentialVerified:
          !isDemo &&
          (credentialStatus == 'approved' ||
              json['credential_verified'] == true ||
              json['credentials_verified'] == true ||
              json['is_verified'] == true ||
              json['verified'] == true),
      isDemo: isDemo,
      title: _optionalString(
        json['title'] ?? json['qualification'] ?? json['specialty'],
      ),
      clinicName: _optionalString(json['clinic_name'] ?? json['clinicName']),
      region: _optionalString(json['region']),
      languages: _stringList(
        json['languages'] ??
            json['language'] ??
            json['consultation_languages'],
      ),
      experienceYears: _number(
        json['experience_years'] ?? json['experienceYears'],
      )?.toInt(),
      bio: _optionalString(json['bio'] ?? json['description']),
    );
  }
}

String _stringValue(Object? value, {String fallback = ''}) {
  if (value == null) return fallback;
  return value.toString();
}

String? _optionalString(Object? value) {
  if (value == null) return null;
  final text = value.toString().trim();
  return text.isEmpty ? null : text;
}

num? _number(Object? value) {
  if (value is num) return value;
  if (value is String) return num.tryParse(value);
  return null;
}

List<String> _stringList(Object? value) {
  if (value is String) return [value];
  if (value is List) {
    return value
        .map((item) => item.toString().trim())
        .where((item) => item.isNotEmpty)
        .toList(growable: false);
  }
  return const [];
}
