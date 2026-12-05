# Copper Ford: harmonic verge A/B

This local experiment uses the pinned v21 release as the baseline. The build replaces only terrain implementation classes in that release and verifies the result. Run .\tools\copper-ford\build-harmonic.ps1 to rebuild. No files in the main repository are changed.

The clearing pass captures the original heightmap and a mask for the transition band. The solver spreads height corrections from the near edge with zero correction at the outer edge, then eases to zero over the last eight blocks. Authored paths and apron tiles, well surroundings, masked columns and existing platform ramps retain the v21 logic. Existing water, protected-volume and placement checks still apply.

For an A/B in SecondClient make two new worlds with the same seed. The experiment is enabled by default; use JVM option -Dsimulation.copperFord.classicVerge=true for the v21 baseline. Do not compare by switching modes in an already-generated world. If generation is interrupted after the clearing phase starts, a reload falls back to the existing v21 continuation rather than solving on a partial snapshot. Let the village finish in each run.

Compare the outer and inner seams, visible cuts/fill and generation time. The synthetic and v21 verifiers do not evaluate the in-game appearance or real generation time.
