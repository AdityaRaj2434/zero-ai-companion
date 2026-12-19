#!/usr/bin/env python3
"""JVM checks with test-only org.json; engine tests use fake Android/transport/storage."""
import argparse
from pathlib import Path
import subprocess
p=argparse.ArgumentParser()
p.add_argument('--json-jar',type=Path,required=True,help='Test-only org.json JAR (do not package into the app)')
a=p.parse_args()
root=Path(__file__).resolve().parents[1]
src=root/'app/src/main/java/dev/zero/companion'
out=root/'build/jvm-tests'
out.mkdir(parents=True,exist_ok=True)
classes=['ApiKeyValidator','LanguagePolicy','OperatorPolicy','DecisionEngine','AgentProtocol','SafeCalculator','ResearchEvidence','ResearchStore','AgentEngine','LiveProtocol','PlacementPlanner']
tests=['ApiKeyValidatorTest','LanguagePolicyTest','OperatorPolicyTest','OperatorSimulationTest','DecisionEngineTest','AgentProtocolTest','AgentEngineTest','LiveProtocolTest','PlacementPlannerTest']
files=[src/(c+'.java') for c in classes]+[root/'tests'/(c+'.java') for c in tests]+sorted((root/'tests/jvm-stubs').rglob('*.java'))
subprocess.run(['java','com.sun.tools.javac.Main','-cp',str(a.json_jar.resolve()),'-d',str(out),*map(str,files)],check=True)
for c in tests:
    subprocess.run(['java','-cp',str(out)+':'+str(a.json_jar.resolve()),'dev.zero.companion.'+c],check=True,timeout=35)
