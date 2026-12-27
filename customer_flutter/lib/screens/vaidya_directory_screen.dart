import 'package:flutter/material.dart';

import '../api/ayurbot_api.dart';
import '../models/catalog_models.dart';
import '../theme/app_theme.dart';
import 'appointment_screen.dart';
import 'screen_components.dart';

class VaidyaDirectoryScreen extends StatefulWidget {
  const VaidyaDirectoryScreen({super.key, required this.api});

  final AyurbotApi api;

  @override
  State<VaidyaDirectoryScreen> createState() => _VaidyaDirectoryScreenState();
}

class _VaidyaDirectoryScreenState extends State<VaidyaDirectoryScreen> {
  final _regionController = TextEditingController(text: 'Kerala');
  final _languageController = TextEditingController();
  List<Vaidya> _vaidhyas = [];
  bool _loading = true;
  String? _error;

  @override
  void initState() {
    super.initState();
    _load();
  }

  @override
  void dispose() {
    _regionController.dispose();
    _languageController.dispose();
    super.dispose();
  }

  Future<void> _load() async {
    setState(() {
      _loading = true;
      _error = null;
    });
    try {
      final vaidhyas = await widget.api.getVaidhyas(
        region: _regionController.text.trim(),
        language: _languageController.text.trim(),
      );
      if (!mounted) return;
      setState(() {
        _vaidhyas = vaidhyas
            .where((person) => person.credentialVerified || person.isDemo)
            .toList();
        _loading = false;
      });
    } on ApiException catch (error) {
      if (!mounted) return;
      setState(() {
        _error = error.message;
        _loading = false;
      });
    }
  }

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      body: SafeArea(
        child: Column(
          children: [
            const ScreenHeader(
              eyebrow: 'Care, grounded in trust',
              title: 'Meet your\nVaidya.',
              subtitle: 'Reviewed practitioners and clearly labeled local demo profiles.',
            ),
            Padding(
              padding: const EdgeInsets.symmetric(horizontal: 20),
              child: Row(
                children: [
                  Expanded(
                    child: TextField(
                      controller: _regionController,
                      textInputAction: TextInputAction.next,
                      decoration: const InputDecoration(
                        hintText: 'Region',
                        prefixIcon: Icon(Icons.location_on_outlined),
                        isDense: true,
                      ),
                    ),
                  ),
                  const SizedBox(width: 8),
                  Expanded(
                    child: TextField(
                      controller: _languageController,
                      textInputAction: TextInputAction.search,
                      onSubmitted: (_) => _load(),
                      decoration: const InputDecoration(
                        hintText: 'Language',
                        prefixIcon: Icon(Icons.translate),
                        isDense: true,
                      ),
                    ),
                  ),
                  const SizedBox(width: 5),
                  IconButton.filled(
                    onPressed: _load,
                    tooltip: 'Search practitioners',
                    icon: const Icon(Icons.search),
                  ),
                ],
              ),
            ),
            const SizedBox(height: 18),
            Expanded(
              child: _loading
                  ? const Center(child: CircularProgressIndicator())
                  : _error != null
                  ? LoadError(message: _error!, onRetry: _load)
                  : _vaidhyas.isEmpty
                  ? const _EmptyVaidhyas()
                  : RefreshIndicator(
                      onRefresh: _load,
                      child: ListView(
                        padding: const EdgeInsets.fromLTRB(20, 0, 20, 18),
                        children: [
                          Text(
                            'Practitioners near you',
                            style: Theme.of(context).textTheme.titleLarge
                                ?.copyWith(fontWeight: FontWeight.w700),
                          ),
                          const SizedBox(height: 14),
                          for (final vaidya in _vaidhyas) ...[
                            _VaidyaCard(
                              vaidya: vaidya,
                              onRequest: () => _openAppointment(vaidya),
                            ),
                            const SizedBox(height: 12),
                          ],
                        ],
                      ),
                    ),
            ),
          ],
        ),
      ),
    );
  }

  Future<void> _openAppointment(Vaidya vaidya) {
    return Navigator.of(context).push(
      MaterialPageRoute<void>(
        builder: (_) => AppointmentScreen(api: widget.api, vaidya: vaidya),
      ),
    );
  }
}

class _EmptyVaidhyas extends StatelessWidget {
  const _EmptyVaidhyas();

  @override
  Widget build(BuildContext context) {
    return Center(
      child: Padding(
        padding: const EdgeInsets.all(28),
        child: Column(
          mainAxisSize: MainAxisSize.min,
          children: [
            const Icon(Icons.person_search_outlined, size: 44),
            const SizedBox(height: 12),
            Text(
              'No verified Vaidhyas found',
              style: Theme.of(context).textTheme.titleMedium,
            ),
            const SizedBox(height: 6),
            const Text('Try a different region or language.'),
          ],
        ),
      ),
    );
  }
}

class _VaidyaCard extends StatelessWidget {
  const _VaidyaCard({required this.vaidya, required this.onRequest});

  final Vaidya vaidya;
  final VoidCallback onRequest;

  @override
  Widget build(BuildContext context) {
    return Card(
      child: Padding(
        padding: const EdgeInsets.all(16),
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            Row(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                CircleAvatar(
                  radius: 26,
                  backgroundColor: AppColors.champagneLight,
                  child: Text(
                    vaidya.name.trim().isEmpty
                        ? 'V'
                        : vaidya.name.trim()[0].toUpperCase(),
                    style: const TextStyle(
                      color: AppColors.champagne,
                      fontWeight: FontWeight.w800,
                      fontSize: 20,
                    ),
                  ),
                ),
                const SizedBox(width: 13),
                Expanded(
                  child: Column(
                    crossAxisAlignment: CrossAxisAlignment.start,
                    children: [
                      Text(
                        vaidya.name,
                        style: Theme.of(context).textTheme.titleMedium
                            ?.copyWith(fontWeight: FontWeight.w700),
                      ),
                      if (vaidya.title != null) ...[
                        const SizedBox(height: 3),
                        Text(
                          vaidya.title!,
                          style: Theme.of(context).textTheme.bodySmall
                              ?.copyWith(color: AppColors.inkSoft),
                        ),
                      ],
                      const SizedBox(height: 6),
                      vaidya.isDemo
                          ? const _DemoBadge()
                          : const _VerifiedBadge(),
                    ],
                  ),
                ),
              ],
            ),
            if (vaidya.clinicName != null || vaidya.region != null) ...[
              const SizedBox(height: 14),
              if (vaidya.clinicName != null)
                _InfoRow(
                  icon: Icons.local_hospital_outlined,
                  text: vaidya.clinicName!,
                ),
              if (vaidya.region != null)
                _InfoRow(
                  icon: Icons.location_on_outlined,
                  text: vaidya.region!,
                ),
            ],
            if (vaidya.experienceYears != null ||
                vaidya.languages.isNotEmpty) ...[
              const SizedBox(height: 9),
              Text(
                [
                  if (vaidya.experienceYears != null)
                    '${vaidya.experienceYears} years experience',
                  if (vaidya.languages.isNotEmpty) vaidya.languages.join(' · '),
                ].join('  •  '),
                style: Theme.of(context).textTheme.bodySmall
                    ?.copyWith(color: AppColors.inkSoft),
              ),
            ],
            if (vaidya.bio != null) ...[
              const SizedBox(height: 10),
              Text(vaidya.bio!, maxLines: 3, overflow: TextOverflow.ellipsis),
            ],
            const SizedBox(height: 14),
            if (vaidya.isDemo)
              Text(
                'Demo profile only. Appointment requests are disabled.',
                style: Theme.of(context).textTheme.bodySmall
                    ?.copyWith(color: AppColors.inkSoft),
              )
            else
              SizedBox(
                width: double.infinity,
                child: OutlinedButton.icon(
                  onPressed: onRequest,
                  icon: const Icon(Icons.calendar_month_outlined),
                  label: const Text('Request an appointment'),
                ),
              ),
          ],
        ),
      ),
    );
  }
}

class _VerifiedBadge extends StatelessWidget {
  const _VerifiedBadge();

  @override
  Widget build(BuildContext context) {
    return DecoratedBox(
      decoration: BoxDecoration(
        color: AppColors.emerald.withValues(alpha: 0.1),
        borderRadius: BorderRadius.circular(20),
      ),
      child: const Padding(
        padding: EdgeInsets.symmetric(horizontal: 8, vertical: 4),
        child: Row(
          mainAxisSize: MainAxisSize.min,
          children: [
            Icon(Icons.verified, color: AppColors.emerald, size: 14),
            SizedBox(width: 4),
            Text(
              'Credentials verified',
              style: TextStyle(
                color: AppColors.emerald,
                fontSize: 11,
                fontWeight: FontWeight.w700,
              ),
            ),
          ],
        ),
      ),
    );
  }
}

class _DemoBadge extends StatelessWidget {
  const _DemoBadge();

  @override
  Widget build(BuildContext context) {
    return DecoratedBox(
      decoration: BoxDecoration(
        color: AppColors.champagneLight,
        borderRadius: BorderRadius.circular(20),
      ),
      child: const Padding(
        padding: EdgeInsets.symmetric(horizontal: 8, vertical: 4),
        child: Row(
          mainAxisSize: MainAxisSize.min,
          children: [
            Icon(Icons.info_outline, color: AppColors.champagne, size: 14),
            SizedBox(width: 4),
            Text(
              'DEMO - NOT VERIFIED',
              style: TextStyle(
                color: AppColors.champagne,
                fontSize: 11,
                fontWeight: FontWeight.w700,
              ),
            ),
          ],
        ),
      ),
    );
  }
}

class _InfoRow extends StatelessWidget {
  const _InfoRow({required this.icon, required this.text});

  final IconData icon;
  final String text;

  @override
  Widget build(BuildContext context) {
    return Padding(
      padding: const EdgeInsets.only(bottom: 5),
      child: Row(
        children: [
          Icon(icon, size: 16, color: AppColors.inkSoft),
          const SizedBox(width: 7),
          Expanded(
            child: Text(text, style: Theme.of(context).textTheme.bodySmall),
          ),
        ],
      ),
    );
  }
}
