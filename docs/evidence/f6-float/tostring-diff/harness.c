/* Reads Gen.java's lines and compares siyo_rt_format_double with each (see Gen.java). */
#define main siyo_rt_unused_main
#include "siyo_rt.c"
#undef main
void siyo_program(void) {}
int main(int argc, char **argv) {
    FILE *in = fopen(argv[1], "r");
    char line[128];
    long total = 0, bad = 0;
    while (fgets(line, sizeof line, in)) {
        char *tab = strchr(line, '\t');
        *tab = 0;
        char *want = tab + 1;
        want[strcspn(want, "\n")] = 0;
        uint64_t bits = strtoull(line, NULL, 16);
        char got[40];
        int n = siyo_rt_format_double(siyo_rt_double_of(bits), got);
        got[n] = 0;
        total++;
        if (strcmp(got, want) != 0) { if (bad < 20) printf("MISMATCH %s want %s got %s\n", line, want, got); bad++; }
    }
    printf("%ld values, %ld mismatches\n", total, bad);
    return bad != 0;
}
