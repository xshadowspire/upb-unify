using ImageProcessor.Services;

var builder = WebApplication.CreateBuilder(args);

// Add services to the container.

builder.Services.AddControllers();
builder.Services.AddScoped<FilterService>();
builder.Services.AddHttpClient<FilterService>();
// Learn more about configuring OpenAPI at https://aka.ms/aspnet/openapi
builder.Services.AddOpenApi();


var app = builder.Build();

// Configure the HTTP request pipeline.
if (app.Environment.IsDevelopment())
{
    app.MapOpenApi();
}

app.UseAuthorization();

app.MapControllers();

// Health check pentru Docker și pentru backend-ul Spring.
app.MapGet("/health", () => Results.Ok(new { status = "UP" }));

app.Run();
