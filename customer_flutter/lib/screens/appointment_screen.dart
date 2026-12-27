import 'package:flutter/material.dart';

import '../api/ayurbot_api.dart';
import '../models/catalog_models.dart';
import '../theme/app_theme.dart';

class AppointmentScreen extends StatefulWidget {
  const AppointmentScreen({super.key, required this.api, required this.vaidya});

  final AyurbotApi api;
  final Vaidya vaidya;

  @override
  State<AppointmentScreen> createState() => _AppointmentScreenState();
}

class _AppointmentScreenState extends State<AppointmentScreen> {
  final _formKey = GlobalKey<FormState>();
  final _nameController = TextEditingController();
  final _phoneController = TextEditingController();
  late String _language;
  DateTime? _preferredTime;
  bool _consent = false;
  bool _submitting = false;
  String? _error;
  bool _submitted = false;

  static const _supportedLanguages = [
    'English',
    'हिन्दी',
    'മലയാളം',
    'தமிழ்',
    'ಕನ್ನಡ',
    'తెలుగు',
  ];

  @override
  void initState() {
    super.initState();
    _language = widget.vaidya.languages.firstWhere(
      _supportedLanguages.contains,
      orElse: () => 'English',
    );
  }

  @override
  void dispose() {
    _nameController.dispose();
    _phoneController.dispose();
    super.dispose();
  }

  Future<void> _selectPreferredTime() async {
    final now = DateTime.now();
    final initialDate = _preferredTime ?? now.add(const Duration(days: 1));
    final date = await showDatePicker(
      context: context,
      initialDate: initialDate.isBefore(now) ? now : initialDate,
      firstDate: DateTime(now.year, now.month, now.day),
      lastDate: DateTime(now.year + 2),
    );
    if (date == null || !mounted) return;
    final time = await showTimePicker(
      context: context,
      initialTime: _preferredTime == null
          ? const TimeOfDay(hour: 10, minute: 0)
          : TimeOfDay.fromDateTime(_preferredTime!),
    );
    if (time == null || !mounted) return;
    final selected = DateTime(
      date.year,
      date.month,
      date.day,
      time.hour,
      time.minute,
    );
    if (selected.isBefore(DateTime.now())) {
      setState(() {
        _error = 'Choose a future date and time.';
      });
      return;
    }
    setState(() {
      _preferredTime = selected;
      _error = null;
    });
  }

  Future<void> _submit() async {
    FocusScope.of(context).unfocus();
    if (!_formKey.currentState!.validate()) return;
    if (_preferredTime == null) {
      setState(() => _error = 'Choose a preferred date and time.');
      return;
    }
    if (!_consent) {
      setState(
        () => _error = 'Please review and accept the consent disclosure.',
      );
      return;
    }
    setState(() {
      _submitting = true;
      _error = null;
    });
    try {
      await widget.api.createConsultationRequest(
        vaidhyaId: widget.vaidya.id,
        fullName: _nameController.text,
        phone: _phoneController.text,
        preferredLanguage: _language,
        preferredTime: _preferredTime!,
      );
      if (!mounted) return;
      setState(() {
        _submitting = false;
        _submitted = true;
      });
    } on ApiException catch (error) {
      if (!mounted) return;
      setState(() {
        _submitting = false;
        _error = error.message;
      });
    }
  }

  @override
  Widget build(BuildContext context) {
    if (_submitted) return _successView(context);
    return Scaffold(
      appBar: AppBar(title: const Text('Appointment request')),
      body: SafeArea(
        child: Form(
          key: _formKey,
          child: ListView(
            padding: const EdgeInsets.fromLTRB(20, 8, 20, 28),
            children: [
              Text(
                'Request a time with',
                style: Theme.of(context).textTheme.bodyMedium
                    ?.copyWith(color: AppColors.inkSoft),
              ),
              const SizedBox(height: 5),
              Text(
                widget.vaidya.name,
                style: Theme.of(context).textTheme.headlineSmall
                    ?.copyWith(fontWeight: FontWeight.w700),
              ),
              const SizedBox(height: 22),
              TextFormField(
                controller: _nameController,
                textCapitalization: TextCapitalization.words,
                textInputAction: TextInputAction.next,
                decoration: const InputDecoration(
                  labelText: 'Full name',
                  prefixIcon: Icon(Icons.person_outline),
                ),
                validator: validateFullName,
              ),
              const SizedBox(height: 14),
              TextFormField(
                controller: _phoneController,
                keyboardType: TextInputType.phone,
                textInputAction: TextInputAction.next,
                decoration: const InputDecoration(
                  labelText: 'Phone number',
                  hintText: '10–15 digits',
                  prefixIcon: Icon(Icons.phone_outlined),
                ),
                validator: validatePhone,
              ),
              const SizedBox(height: 14),
              DropdownButtonFormField<String>(
                initialValue: _language,
                decoration: const InputDecoration(
                  labelText: 'Preferred language',
                  prefixIcon: Icon(Icons.translate),
                ),
                items: _supportedLanguages
                    .map(
                      (language) => DropdownMenuItem(
                        value: language,
                        child: Text(language),
                      ),
                    )
                    .toList(growable: false),
                onChanged: (value) {
                  if (value != null) setState(() => _language = value);
                },
              ),
              const SizedBox(height: 14),
              OutlinedButton.icon(
                onPressed: _selectPreferredTime,
                icon: const Icon(Icons.calendar_month_outlined),
                label: Text(
                  _preferredTime == null
                      ? 'Choose preferred date & time'
                      : '${MaterialLocalizations.of(context).formatMediumDate(_preferredTime!)} · '
                            '${TimeOfDay.fromDateTime(_preferredTime!).format(context)}',
                ),
                style: OutlinedButton.styleFrom(
                  minimumSize: const Size.fromHeight(54),
                  alignment: Alignment.centerLeft,
                ),
              ),
              const SizedBox(height: 18),
              Card(
                child: Padding(
                  padding: const EdgeInsets.all(15),
                  child: Column(
                    crossAxisAlignment: CrossAxisAlignment.start,
                    children: [
                      Text(
                        'Before you continue',
                        style: Theme.of(context).textTheme.titleSmall
                            ?.copyWith(fontWeight: FontWeight.w800),
                      ),
                      const SizedBox(height: 7),
                      const Text(
                        'Your name, phone number, preferred language and time '
                        'will be shared with this Vaidya so they can respond '
                        'to your appointment request. This is a request, not a '
                        'confirmed booking. Ayurbot is not an emergency '
                        'service.',
                      ),
                      const SizedBox(height: 6),
                      CheckboxListTile(
                        contentPadding: EdgeInsets.zero,
                        value: _consent,
                        onChanged: (value) =>
                            setState(() => _consent = value ?? false),
                        controlAffinity: ListTileControlAffinity.leading,
                        title: const Text(
                          'I consent to sharing these details for this request.',
                        ),
                      ),
                    ],
                  ),
                ),
              ),
              if (_error != null) ...[
                const SizedBox(height: 12),
                _InlineError(message: _error!),
              ],
              const SizedBox(height: 16),
              FilledButton(
                onPressed: _submitting ? null : _submit,
                child: _submitting
                    ? const SizedBox(
                        height: 20,
                        width: 20,
                        child: CircularProgressIndicator(strokeWidth: 2),
                      )
                    : const Text('Send appointment request'),
              ),
              const SizedBox(height: 10),
              Text(
                'No health history is requested or collected here.',
                textAlign: TextAlign.center,
                style: Theme.of(context).textTheme.bodySmall
                    ?.copyWith(color: AppColors.inkSoft),
              ),
            ],
          ),
        ),
      ),
    );
  }

  Widget _successView(BuildContext context) {
    return Scaffold(
      appBar: AppBar(title: const Text('Appointment request')),
      body: Center(
        child: Padding(
          padding: const EdgeInsets.all(28),
          child: Column(
            mainAxisSize: MainAxisSize.min,
            children: [
              const Icon(
                Icons.check_circle_outline,
                size: 58,
                color: AppColors.emerald,
              ),
              const SizedBox(height: 16),
              Text(
                'Request sent',
                style: Theme.of(context).textTheme.headlineSmall
                    ?.copyWith(fontWeight: FontWeight.w700),
              ),
              const SizedBox(height: 8),
              Text(
                'Your appointment request was received. '
                '${widget.vaidya.name} can follow up using the contact details you shared.',
                textAlign: TextAlign.center,
              ),
              const SizedBox(height: 20),
              FilledButton(
                onPressed: () => Navigator.of(context).pop(),
                child: const Text('Done'),
              ),
            ],
          ),
        ),
      ),
    );
  }
}

String? validateFullName(String? value) {
  if (value == null || value.trim().length < 2) {
    return 'Enter your full name.';
  }
  return null;
}

String? validatePhone(String? value) {
  final digits = (value ?? '').replaceAll(RegExp(r'\D'), '');
  if (digits.length < 10 || digits.length > 15) {
    return 'Enter a valid phone number (10–15 digits).';
  }
  return null;
}

class _InlineError extends StatelessWidget {
  const _InlineError({required this.message});

  final String message;

  @override
  Widget build(BuildContext context) {
    return Container(
      padding: const EdgeInsets.all(12),
      decoration: BoxDecoration(
        color: Theme.of(context).colorScheme.errorContainer,
        borderRadius: BorderRadius.circular(12),
      ),
      child: Row(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Icon(
            Icons.error_outline,
            size: 18,
            color: Theme.of(context).colorScheme.onErrorContainer,
          ),
          const SizedBox(width: 8),
          Expanded(child: Text(message)),
        ],
      ),
    );
  }
}
