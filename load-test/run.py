import os
import subprocess
import shutil

def print_colored(text, color):
    COLORS = {
        'cyan': "\033[34m",
        'yellow': "\033[33m",
        'green': "\033[32m",
        'reset': "\033[0m"
    }
    
    color_code = COLORS.get(color, COLORS['reset'])
    print(f"{color_code}{text}{COLORS['reset']}")

print_colored('***** Python script started *****', 'cyan')

report_folder = "report_folder"
results_file = "results"
count = 1

while os.path.exists(f"{report_folder}{count}") or os.path.exists(f"{results_file}{count}"+".jtl"):
    count += 1

report_folder = f"{report_folder}{count}"
results_file = f"{results_file}{count}"+".jtl"

print_colored(f"Running JMeter with report folder: {report_folder}", 'cyan')

properties_file = "test.properties"
jmeter_test_plan = "bmb_load_test.jmx"

jmeter_command = ['jmeter.bat', "-n", "-t", jmeter_test_plan, "-l", results_file, "-e", "-o", report_folder]

with open(properties_file, "r") as file:
    for line in file:
        line = line.strip()
        if "=" in line:
            key, value = line.split("=", 1)
            jmeter_command.append(f"-J{key}={value}")

print_colored('Running JMeter with the following command:', 'green')
print_colored(" ".join(jmeter_command), 'green')

subprocess.run(jmeter_command)

log_file = "jmeter.log"

try:
    if os.path.exists(results_file):
        shutil.move(results_file, os.path.join(report_folder, results_file))
        print(f"Moved {results_file} to {report_folder}")
    else:
        print(f"Error: {results_file} not found.")

    if os.path.exists(log_file):
        shutil.move(log_file, os.path.join(report_folder, log_file))
        print(f"Moved {log_file} to {report_folder}")
    else:
        print(f"Error: {log_file} not found.")
    
    print_colored('***** Pyhton script finished succesfully *****', 'green')
except Exception as e:
    print_colored('***** Finished with exception while moving files *****','yellow')
    print_colored(f"Failed to move the files: {e}",'yellow')