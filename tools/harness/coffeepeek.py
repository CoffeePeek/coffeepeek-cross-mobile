#!/usr/bin/env python3
"""CoffeePeek workspace, verification and exact-SHA publication entry point."""
import argparse
import json
from pathlib import Path
import sys

from checks import create_plan
from github import GitHub
from publication import prepare_release, publish, release_status, remote_heads
from verification import run_plan
from workspace import HarnessError, Repository, read_json, write_json


def parser():
    result = argparse.ArgumentParser(description=__doc__)
    result.add_argument("--root", default=".", help="Target checkout; defaults to the current working directory")
    commands = result.add_subparsers(dest="action", required=True)
    workspace_arguments(commands.add_parser("doctor"))
    plan_arguments(commands.add_parser("plan"))
    commands.add_parser("verify").add_argument("--plan", required=True)
    release_arguments(commands.add_parser("release-plan"))
    for action in ("publish", "status", "retry"):
        publication_arguments(commands.add_parser(action), action)
    return result


def workspace_arguments(command):
    command.add_argument("--expected-root")
    command.add_argument("--ide-project", help="Project path observed through IDE tooling; omitted = unverified")
    command.add_argument("--bind", action="store_true", help="Bind the shared Git repository to this checkout")
    command.add_argument("--expected-branch", help="Reject a different active branch, even at the same commit")


def plan_arguments(command):
    command.add_argument("--base", default="HEAD", help="Exact revision/ref to compare, including worktree/untracked files")
    command.add_argument("--expected-root")
    command.add_argument("--ide-project")
    command.add_argument("--output", default=".coffeepeek-harness/plan.json")


def release_arguments(command):
    command.add_argument("--targets", nargs="+", choices=("develop", "main"), required=True)
    command.add_argument("--remote", default="origin")
    command.add_argument("--expected-root")
    command.add_argument("--testflight", choices=("develop", "main"), help="Explicit TestFlight request, including develop")
    command.add_argument("--verification", help="Optional exact-source receipt covering the entire publication diff")
    command.add_argument("--output", default=".coffeepeek-harness/release.json")


def publication_arguments(command, action):
    command.add_argument("--plan", required=True)
    command.add_argument("--repository", default="CoffeePeek/coffeepeek-cross-mobile")
    if action in ("publish", "retry"):
        command.add_argument("--execute", action="store_true", help="Perform the explicitly requested remote writes")
    if action == "retry":
        command.add_argument("--run-id", type=int, required=True)


def doctor(repo, args):
    if args.bind:
        if not args.expected_root:
            raise HarnessError("Binding requires an explicit --expected-root")
        repo.bind(args.expected_root)
    return repo.identity(args.expected_root, args.ide_project, args.expected_branch)


def save_plan(repo, args):
    if args.action == "plan":
        value = create_plan(repo, args.base, args.expected_root, args.ide_project)
    else:
        value = prepare_release(repo, args.targets, args.remote, args.expected_root, args.testflight, args.verification)
    path = repo.root / args.output
    write_json(path, value)
    return {**value, "plan_file": str(path)}


def publication(repo, args):
    plan = read_json(repo.root / args.plan)
    if args.action == "publish":
        client = GitHub(repo, args.repository) if plan.get("dispatch_testflight") else None
        return publish(repo, plan, args.execute, client)
    client = GitHub(repo, args.repository)
    if args.action == "status":
        return release_status(repo, plan, client)
    repo.identity(plan["workspace"]["root"])
    heads = remote_heads(repo, plan["remote"], plan["targets"])
    if any(sha != plan["sha"] for sha in heads.values()):
        raise HarnessError("Publication branches moved; cannot retry an older release")
    return client.retry_failed(args.run_id, plan["sha"], args.execute, plan["targets"])


def dispatch(repo, args):
    if args.action == "doctor":
        return doctor(repo, args)
    if args.action in ("plan", "release-plan"):
        return save_plan(repo, args)
    if args.action == "verify":
        return run_plan(repo, read_json(repo.root / args.plan))
    return publication(repo, args)


def main(argv=None):
    try:
        args = parser().parse_args(argv)
        value = dispatch(Repository(args.root), args)
        print(json.dumps(value, ensure_ascii=True, indent=2))
        status = value.get("status")
        return 1 if status == "failed" else 2 if status == "pending" or value.get("heads_match") is False else 0
    except (HarnessError, KeyError, TypeError, ValueError) as error:
        print(json.dumps({"status": "failed", "error": str(error)}))
        return 1


if __name__ == "__main__":
    sys.exit(main())
