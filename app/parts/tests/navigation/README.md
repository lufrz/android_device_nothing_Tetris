# Native Activity navigation checks

Run `./run-tests.sh` to compile the production Activity against small lifecycle
stubs. Checks cover consent and owner gates, remaining routes, removed-route
rejection, repeated taps, saved pages and toolbar Back.

On the phone, verify back gestures from both edges, cancellation, rotation,
scroll restoration, toolbar Back and the return to Settings. Host checks do
not emulate Compose rendering or certify physical window animations.
