<?php

use Illuminate\Support\Facades\Artisan;

Artisan::command('about-api', function () {
    $this->comment('Ayurbot API is ready.');
})->purpose('Display API bootstrap status');
