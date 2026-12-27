<?php

namespace App\Http\Controllers\Api\V1\Admin;

use App\Http\Controllers\Controller;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;
use Illuminate\Support\Facades\DB;
use Illuminate\Support\Facades\Crypt;
use Illuminate\Validation\Rule;
use Symfony\Component\HttpKernel\Exception\ConflictHttpException;

class PractitionerCredentialReviewController extends Controller
{
    public function submit(Request $request, int $seller): JsonResponse
    {
        $validated = $request->validate([
            'credential_type' => ['required', 'string', 'min:2', 'max:120'],
            'credential_reference' => ['required', 'string', 'min:3', 'max:500'],
        ]);

        abort_unless(DB::table('sellers')->where('id', $seller)->where('seller_type', 'vaidhya')->exists(), 404);

        $now = now();
        DB::transaction(function () use ($request, $seller, $validated, $now): void {
            DB::table('practitioner_credentials')->updateOrInsert(
                ['seller_id' => $seller],
                [
                    'credential_type' => $validated['credential_type'],
                    'credential_reference_encrypted' => Crypt::encryptString($validated['credential_reference']),
                    'status' => 'pending',
                    'submitted_by_user_id' => $request->user()->id,
                    'reviewed_by_user_id' => null,
                    'reviewed_at' => null,
                    'reviewer_note' => null,
                    'created_at' => $now,
                    'updated_at' => $now,
                ],
            );

            $this->audit($request, $seller, 'practitioner_credential.submitted', null, 'pending', null);
        });

        return response()->json(['seller_id' => $seller, 'credential_status' => 'pending'], 202);
    }

    public function review(Request $request, int $seller): JsonResponse
    {
        $validated = $request->validate([
            'status' => ['required', Rule::in(['approved', 'rejected'])],
            'reviewer_note' => ['nullable', 'string', 'max:400', Rule::requiredIf(fn () => $request->input('status') === 'rejected')],
        ]);

        DB::transaction(function () use ($request, $seller, $validated): void {
            $credential = DB::table('practitioner_credentials')
                ->where('seller_id', $seller)
                ->lockForUpdate()
                ->first();
            abort_unless($credential, 404, 'Credential evidence not found.');

            if ($credential->status !== 'pending') {
                throw new ConflictHttpException('Only pending credentials can be reviewed.');
            }
            if ($credential->submitted_by_user_id !== null && (int) $credential->submitted_by_user_id === (int) $request->user()->id) {
                throw new ConflictHttpException('Credential submitter cannot review their own submission.');
            }

            $updated = DB::table('practitioner_credentials')
                ->where('id', $credential->id)
                ->where('status', 'pending')
                ->update([
                'status' => $validated['status'],
                'reviewed_by_user_id' => $request->user()->id,
                'reviewed_at' => now(),
                'reviewer_note' => $validated['reviewer_note'] ?? null,
                'updated_at' => now(),
            ]);
            if ($updated !== 1) {
                throw new ConflictHttpException('Credential was reviewed by another administrator.');
            }

            $this->audit(
                $request,
                $seller,
                'practitioner_credential.reviewed',
                $credential->status,
                $validated['status'],
                $validated['reviewer_note'] ?? null,
            );
        });

        return response()->json([
            'seller_id' => $seller,
            'credential_status' => $validated['status'],
            'reviewed_at' => now()->toISOString(),
        ]);
    }

    private function audit(Request $request, int $seller, string $action, ?string $before, string $after, ?string $note): void
    {
        DB::table('audit_logs')->insert([
            'actor_user_id' => $request->user()->id,
            'actor_role' => $request->user()->role,
            'action' => $action,
            'target_type' => 'seller',
            'target_id' => $seller,
            'before_json' => $before === null ? null : json_encode(['status' => $before]),
            'after_json' => json_encode(['credential_status' => $after]),
            'reason_note' => $note,
            'ip_address' => $request->ip(),
            'created_at' => now(),
        ]);
    }
}
