JOLT := jolt
HF := /home/jm/projects/jolt/hyperjay/spec/wire-frames

.PHONY: test unit features manifests

test: unit manifests features

unit:
	$(JOLT) run test/unit/run_all.clj
	$(JOLT) run test/ui_test/parity_run.clj
	$(JOLT) run test/ui_test/event_stream_test.clj

manifests:
	$(JOLT) -m ui_test.cli run --manifest spec/hyperjay_manifest.edn --adapter :fake
	for f in $(HF)/*.edn $(HF)/*.x11.edn; do \
	  $(JOLT) -m ui_test.cli run --manifest $$f --adapter :fake || exit 1; \
	done

features:
	$(JOLT) tools/run_features.clj spec
